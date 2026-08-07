package com.b204.datame.user.account.service;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;
import com.b204.datame._util.cleanup.service.StorageCleanupTaskService;
import com.b204.datame._util.storage.Exception.StorageErrorCode;
import com.b204.datame._util.storage.Exception.StorageException;
import com.b204.datame._util.storage.dto.FileUploadResult;
import com.b204.datame._util.storage.service.StorageFileService;
import com.b204.datame._util.storage.service.StorageService;
import com.b204.datame.mirror.repository.MirrorChatRedisRepository;
import com.b204.datame.persona.repository.PersonaChatRepository;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import com.b204.datame.user.account.domain.FollowEntity;
import com.b204.datame.user.account.dto.req.NicknameRequestDto;
import com.b204.datame.user.account.dto.res.UserInfoResponseDto;
import com.b204.datame.user.account.dto.res.UserSearchResponseDto;
import com.b204.datame.user.account.event.FollowCreatedEvent;
import com.b204.datame.user.account.repository.FollowRepository;
import com.b204.datame.user.auth.service.AccessTokenRevocationService;
import com.b204.datame.user.auth.service.RefreshTokenService;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserImageEntity;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final StorageFileService storageFileService;
    private final FollowRepository followRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AccessTokenRevocationService accessTokenRevocationService;
    private final RefreshTokenService refreshTokenService;
    private final PersonaChatRepository personaChatRepository;
    private final MirrorChatRedisRepository mirrorChatRedisRepository;
    private final StorageCleanupTaskService storageCleanupTaskService;

    @Transactional(readOnly = true)
    public UserInfoResponseDto getUserInfo(Long userId) {
        UserEntity userEntity = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));

        UserImageEntity userImageEntity = userEntity.getUserImageEntity();
        return UserInfoResponseDto.builder()
                .userImageUrl(userImageEntity != null ? userImageEntity.getImagePath() : null)
                .name(userEntity.getName())
                .nickname(userEntity.getNickname())
                .build();
    }

    @Transactional
    public void updateUser(Long userId, NicknameRequestDto request, MultipartFile image) {
        UserEntity userEntity = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));

        String newNickname = request != null ? request.getNickname() : null;
        // 닉네임을 먼저 확인
        if (StringUtils.hasText(newNickname)
                && !newNickname.equals(userEntity.getNickname())) {
            if (userRepository.existsByNickname(newNickname)) {
                throw new UserException(UserErrorCode.DUPLICATE_NICKNAME);
            }
            userEntity.setNickname(newNickname);
            userEntity.setUpdatedAt(LocalDateTime.now());
        }


        if (image != null && !image.isEmpty()) {
            UserImageEntity previousImage = userEntity.getUserImageEntity();
            String previousFileKey = previousImage != null ? previousImage.getFileKey() : null;

            validateFileImageExtension(image);

            FileUploadResult result = storageService.upload(image, "profile-img/");

            enqueueS3Cleanup(userId, previousFileKey);
            registerUploadedFileRollbackCleanup(result.getFileKey());

            // 연관관계 매핑으로 인한 save() 무용
            UserImageEntity newImage = UserImageEntity.builder()
                    .imageName(result.getStoredFileName())
                    .imagePath(result.getFileUrl())
                    .fileKey(result.getFileKey())
                    .fileSize(result.getFileSize())
                    .build();
            userEntity.setUserImageEntity(newImage);
            userEntity.setUpdatedAt(LocalDateTime.now());
        }
    }

    @Transactional
    public void deleteUser(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));

        List<Long> mirrorChatIds = mirrorChatRedisRepository.findAllChatIdsByUserId(userId);
        List<Long> personaChatIds = personaChatRepository.findChatIdsByOwnerUserId(userId);

        UserImageEntity userImage = user.getUserImageEntity();

        if (userImage != null && StringUtils.hasText(userImage.getFileKey())) {
            storageCleanupTaskService.enqueue(
                    userId,
                    StorageCleanupTaskType.S3_OBJECT,
                    userImage.getFileKey()
            );
        }
        for (Long mirrorChatId : mirrorChatIds) {
            storageCleanupTaskService.enqueue(
                    userId,
                    StorageCleanupTaskType.MIRROR_CHAT,
                    mirrorChatId.toString()
            );
        }
        for (Long personaChatId : personaChatIds) {
            storageCleanupTaskService.enqueue(
                    userId,
                    StorageCleanupTaskType.PERSONA_CHAT,
                    personaChatId.toString()
            );
        }
        storageCleanupTaskService.enqueue(
                userId,
                StorageCleanupTaskType.ACCESS_TOKEN_REVOCATION,
                userId.toString()
        );
        storageCleanupTaskService.enqueue(
                userId,
                StorageCleanupTaskType.REFRESH_TOKEN_REVOCATION,
                userId.toString()
        );

        registerTokenRevocation(userId);
        personaChatRepository.clearVisitorByUserId(userId);

        userRepository.delete(user);
    }

    @Transactional
    public void deleteUserImage(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));
        UserImageEntity userImageEntity = user.getUserImageEntity();

        // DB 변경과 같은 트랜잭션에 삭제 작업을 남기고 실제 S3 삭제는 scheduler에 맡긴다.
        if(userImageEntity != null){
            enqueueS3Cleanup(userId, userImageEntity.getFileKey());
            user.setUserImageEntity(null);
        }
    }

    @Transactional(readOnly = true)
    public List<UserSearchResponseDto> searchUsers(Long userId, String keyword) {
        if(keyword == null || keyword.isBlank() || keyword.isEmpty()) return List.of();

        keyword = keyword.strip();
        return userRepository.findByNicknameContainsIgnoreCaseOrNameContainingIgnoreCaseOrderByNicknameAsc(keyword, keyword)
                .stream()
                .filter(userEntity -> !userEntity.getUserId().equals(userId))
                .map(UserSearchResponseDto::from).toList();
    }

    @Transactional
    public void follow(Long userId, Long targetUserId) {
        UserEntity source = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));
        if(userId.equals(targetUserId))
            throw new UserException(UserErrorCode.CANNOT_FOLLOW_SELF);
        UserEntity target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));
        if(followRepository.existsBySource_UserIdAndTarget_UserId(userId, targetUserId))
            throw new UserException(UserErrorCode.ALREADY_FOLLOWING);

        try {
            FollowEntity follow = followRepository.saveAndFlush(
                    FollowEntity.builder()
                            .source(source)
                            .target(target)
                            .build()
            );
            eventPublisher.publishEvent(new FollowCreatedEvent(
                    follow.getFollowId(),
                    source.getUserId(),
                    target.getUserId(),
                    source.getName()
            ));
        } catch (DataIntegrityViolationException e) {
            if (isFollowUniqueConstraintViolation(e)) {
                throw new UserException(UserErrorCode.ALREADY_FOLLOWING);
            }
            throw e;
        }

    }

    @Transactional
    public void unfollow(Long userId, Long targetUserId) {
        if(!userRepository.existsById(userId))
            throw new UserException(UserErrorCode.NOT_EXISTS_USER);
        if(userId.equals(targetUserId))
            throw new UserException(UserErrorCode.CANNOT_UNFOLLOW_SELF);
        if(!userRepository.existsById(targetUserId))
            throw new UserException(UserErrorCode.NOT_EXISTS_USER);

        long deletedCount =
                followRepository.deleteBySource_UserIdAndTarget_UserId(userId, targetUserId);

        if (deletedCount == 0) {
            throw new UserException(UserErrorCode.ALREADY_UNFOLLOWING);
        }
    }

    @Transactional
    public void followerBan(Long userId, Long targetUserId) {
        if(!userRepository.existsById(userId))
            throw new UserException(UserErrorCode.NOT_EXISTS_USER);
        if(userId.equals(targetUserId))
            throw new UserException(UserErrorCode.CANNOT_BAN_SELF);

        if(!userRepository.existsById(targetUserId))
            throw new UserException(UserErrorCode.NOT_EXISTS_USER);

        long deletedCount =
                followRepository.deleteBySource_UserIdAndTarget_UserId(targetUserId, userId);

        if (deletedCount == 0) {
            throw new UserException(UserErrorCode.ALREADY_UNFOLLOWING);
        }
    }
    @Transactional(readOnly = true)
    public List<UserSearchResponseDto> myFollowing(Long userId) {
        if(!userRepository.existsById(userId))
            throw new UserException(UserErrorCode.NOT_EXISTS_USER);
        return followRepository.findBySource_UserId(userId)
                .stream().map(followEntity ->UserSearchResponseDto.from(followEntity.getTarget()))
                .toList();
    }
    @Transactional(readOnly = true)
    public List<UserSearchResponseDto> myFollowers(Long userId) {
        if(!userRepository.existsById(userId))
            throw new UserException(UserErrorCode.NOT_EXISTS_USER);
        return followRepository.findByTarget_UserId(userId)
                .stream().map(followEntity ->UserSearchResponseDto.from(followEntity.getSource()))
                .toList();
    }

    //////////////////////////////////////////////////////

    // 파일 확장자 검사
    private void validateFileImageExtension(MultipartFile file) {
        storageFileService.validateFile(file);

        String contentType = file.getContentType();
        String extension = storageFileService.getExtension(file).toLowerCase(Locale.ROOT);

        if (!StringUtils.hasText(contentType)) {
            throw new StorageException(StorageErrorCode.INVALID_FILE_EXTENSION);
        }

        boolean validPair = switch (contentType) {
            case MediaType.IMAGE_JPEG_VALUE
                    -> extension.equals(".jpg") || extension.equals(".jpeg");
            case MediaType.IMAGE_PNG_VALUE
                    -> extension.equals(".png");
            case "image/webp"
                    -> extension.equals(".webp");
            default
                    -> false;
        };
        if (!validPair) {
            throw new StorageException(StorageErrorCode.INVALID_FILE_EXTENSION);
        }
    }

    private void enqueueS3Cleanup(Long userId, String fileKey) {
        if (!StringUtils.hasText(fileKey)) {
            return;
        }
        storageCleanupTaskService.enqueue(
                userId,
                StorageCleanupTaskType.S3_OBJECT,
                fileKey
        );
    }

    // 새 파일 업로드 뒤 DB 트랜잭션이 롤백되면 새 파일만 즉시 보상 삭제한다.
    private void registerUploadedFileRollbackCleanup(String newFileKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteSafely(newFileKey, "트랜잭션 동기화 등록 실패로 새 프로필 이미지 정리");
            throw new IllegalStateException("프로필 이미지 변경에는 활성 트랜잭션이 필요합니다.");
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    deleteSafely(newFileKey, "롤백된 새 프로필 이미지 정리");
                }
            }
        });
    }

    private void registerTokenRevocation(Long userId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("회원 탈퇴에는 활성 트랜잭션이 필요합니다.");
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                revokeAccessTokensSafely(userId);
                revokeRefreshTokensSafely(userId);
            }
        });
    }

    private void revokeAccessTokensSafely(Long userId) {
        try {
            accessTokenRevocationService.revokeAllByUserId(userId);
        } catch (RuntimeException exception) {
            log.error("Access token 즉시 폐기에 실패했습니다. cleanup scheduler가 재시도합니다. userId={}",
                    userId, exception);
        }
    }

    private void revokeRefreshTokensSafely(Long userId) {
        try {
            refreshTokenService.revokeAllByUserId(userId);
        } catch (RuntimeException exception) {
            log.error("Refresh token 즉시 폐기에 실패했습니다. cleanup scheduler가 재시도합니다. userId={}",
                    userId, exception);
        }
    }

    private void deleteSafely(String fileKey, String operation) {
        if (!StringUtils.hasText(fileKey)) {
            return;
        }

        try {
            storageService.delete(fileKey);
        } catch (RuntimeException e) {
            log.error("{} 실패. fileKey={}", operation, fileKey, e);
        }
    }

    // 예외 처리 확인 메서드
    private boolean isFollowUniqueConstraintViolation(Throwable throwable) {
        while (throwable != null) {
            if (throwable instanceof ConstraintViolationException exception) {
                return "uk_follow_source_target"
                        .equalsIgnoreCase(exception.getConstraintName());
            }

            throwable = throwable.getCause();
        }

        return false;
    }
}
