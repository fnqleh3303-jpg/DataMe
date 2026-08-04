package com.b204.datame.profile.share.service;

import com.b204.datame.profile.repository.ProfileRepository;
import com.b204.datame.profile.share.domain.ProfileShareSettingEntity;
import com.b204.datame.profile.share.dto.req.ProfileShareRelationUpdateRequest;
import com.b204.datame.profile.share.dto.req.ProfileShareSettingsUpdateRequest;
import com.b204.datame.profile.share.dto.res.ProfileShareRelationResponse;
import com.b204.datame.profile.share.dto.res.ProfileShareSettingsResponse;
import com.b204.datame.profile.share.exception.ProfileShareErrorCode;
import com.b204.datame.profile.share.exception.ProfileShareException;
import com.b204.datame.profile.share.repository.ProfileShareSettingRepository;
import com.b204.datame.relation.domain.RelationEntity;
import com.b204.datame.relation.repository.RelationTypeRepository;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProfileShareSettingService {

    private static final String SHARE_PATH_PREFIX = "/u/";

    private final ProfileShareSettingRepository profileShareSettingRepository;
    private final ProfileRepository profileRepository;
    private final RelationTypeRepository relationTypeRepository;
    private final UserRepository userRepository;

    /** 설정 행이 없는 관계도 비공개 상태로 포함해 전체 관계 목록을 반환한다. */
    @Transactional(readOnly = true)
    public ProfileShareSettingsResponse getSettings(Long userId) {
        validateUser(userId);
        return buildResponse(userId);
    }

    /**
     * 요청 전체를 먼저 검증한 뒤 포함된 관계만 저장한다.
     * 검증 또는 flush가 실패하면 트랜잭션 전체가 롤백되어 일부 관계만 바뀌지 않는다.
     */
    @Transactional
    public ProfileShareSettingsResponse updateSettings(
            Long userId,
            ProfileShareSettingsUpdateRequest request
    ) {
        UserEntity user = findUser(userId);
        List<RelationEntity> relations = relationTypeRepository.findAllByOrderByIdAsc();
        Map<Long, RelationEntity> relationById = relations.stream()
                .collect(Collectors.toMap(RelationEntity::getId, Function.identity()));

        validateUpdates(request.relations(), relationById.keySet());

        Set<Long> profileRelationIds = new HashSet<>(
                profileRepository.findDistinctRelationIdsByUserId(userId)
        );
        validateProfilesReady(request.relations(), profileRelationIds);

        Map<Long, ProfileShareSettingEntity> settingByRelationId = currentSettingsByUserId(userId);
        List<ProfileShareSettingEntity> changedSettings = new ArrayList<>();

        for (ProfileShareRelationUpdateRequest update : request.relations()) {
            ProfileShareSettingEntity setting = settingByRelationId.get(update.relationId());
            if (setting == null) {
                setting = ProfileShareSettingEntity.create(
                        user,
                        relationById.get(update.relationId()),
                        update.isPublic()
                );
            } else {
                setting.updatePublic(update.isPublic());
            }
            changedSettings.add(setting);
        }

        try {
            // 저장 SQL을 즉시 실행해 UNIQUE 충돌을 프로필 공유 설정 오류로 변환한다.
            profileShareSettingRepository.saveAllAndFlush(changedSettings);
        } catch (DataIntegrityViolationException exception) {
            throw new ProfileShareException(ProfileShareErrorCode.PROFILE_SHARE_SETTING_CONFLICT);
        }

        return buildResponse(userId);
    }

    private void validateUpdates(List<ProfileShareRelationUpdateRequest> updates, Set<Long> validRelationIds) {
        Set<Long> requestedRelationIds = new HashSet<>();
        for (ProfileShareRelationUpdateRequest update : updates) {
            if (!requestedRelationIds.add(update.relationId())) {
                throw new ProfileShareException(ProfileShareErrorCode.DUPLICATE_RELATION_ID);
            }
            if (!validRelationIds.contains(update.relationId())) {
                throw new ProfileShareException(ProfileShareErrorCode.INVALID_RELATION_ID);
            }
        }
    }

    private void validateProfilesReady(
            List<ProfileShareRelationUpdateRequest> updates,
            Set<Long> profileRelationIds
    ) {
        boolean hasUnreadyPublicRequest = updates.stream()
                .anyMatch(update -> Boolean.TRUE.equals(update.isPublic())
                        && !profileRelationIds.contains(update.relationId()));

        if (hasUnreadyPublicRequest) {
            throw new ProfileShareException(ProfileShareErrorCode.PROFILE_NOT_READY);
        }
    }

    private ProfileShareSettingsResponse buildResponse(Long userId) {
        List<RelationEntity> relations = relationTypeRepository.findAllByOrderByIdAsc();
        Map<Long, ProfileShareSettingEntity> settingByRelationId = currentSettingsByUserId(userId);
        Set<Long> profileRelationIds = new HashSet<>(
                profileRepository.findDistinctRelationIdsByUserId(userId)
        );

        List<ProfileShareRelationResponse> relationResponses = relations.stream()
                .map(relation -> toResponse(
                        relation,
                        settingByRelationId.get(relation.getId()),
                        profileRelationIds.contains(relation.getId())
                ))
                .toList();

        return new ProfileShareSettingsResponse(SHARE_PATH_PREFIX + userId, relationResponses);
    }

    private Map<Long, ProfileShareSettingEntity> currentSettingsByUserId(Long userId) {
        // 잘못된 중복 데이터가 있더라도 응답 조립에서 조용히 덮어쓰지 않도록 명시적으로 실패시킨다.
        return profileShareSettingRepository.findAllByUser_UserId(userId).stream()
                .collect(Collectors.toMap(
                        setting -> setting.getRelation().getId(),
                        Function.identity(),
                        (first, second) -> {
                            throw new ProfileShareException(
                                    ProfileShareErrorCode.PROFILE_SHARE_SETTING_CONFLICT
                            );
                        },
                        LinkedHashMap::new
                ));
    }

    private ProfileShareRelationResponse toResponse(
            RelationEntity relation,
            ProfileShareSettingEntity setting,
            boolean hasProfile
    ) {
        // 프로필이 사라진 관계는 저장값이 true여도 방문자에게 공개되지 않도록 false로 응답한다.
        boolean isPublic = hasProfile && setting != null && setting.isPublic();
        return new ProfileShareRelationResponse(
                relation.getId(),
                relation.getRelationType(),
                isPublic,
                hasProfile
        );
    }

    private void validateUser(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new UserException(UserErrorCode.NOT_EXISTS_USER);
        }
    }

    private UserEntity findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));
    }
}
