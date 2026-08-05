package com.b204.datame.user.account.service;

import com.b204.datame._util.storage.dto.FileUploadResult;
import com.b204.datame._util.storage.service.StorageFileService;
import com.b204.datame._util.storage.service.StorageService;
import com.b204.datame.user.account.dto.res.UserInfoResponseDto;
import com.b204.datame.user.account.repository.FollowRepository;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserImageEntity;
import com.b204.datame.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final StorageService storageService = mock(StorageService.class);
    private final StorageFileService storageFileService = new StorageFileService();
    private final FollowRepository followRepository = mock(FollowRepository.class);
    private final UserService userService =
            new UserService(userRepository, storageService, storageFileService, followRepository);

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void returnsNullImageUrlWhenUserHasNoProfileImage() {
        UserEntity user = user(null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        UserInfoResponseDto result = userService.getUserInfo(1L);

        assertThat(result.getUserImageUrl()).isNull();
        assertThat(result.getNickname()).isEqualTo("nickname");
    }

    @Test
    void deletesPreviousFileOnlyAfterCommit() {
        UserEntity user = user(image("old-key", "https://example.com/old.jpg"));
        MockMultipartFile image = profileImage();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(storageService.upload(image, "profile-img/")).thenReturn(uploadResult());
        TransactionSynchronizationManager.initSynchronization();

        userService.updateUser(1L, null, image);

        verify(storageService, never()).delete("old-key");
        assertThat(user.getUserImageEntity().getFileKey()).isEqualTo("new-key");

        List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager.getSynchronizations();
        synchronizations.forEach(TransactionSynchronization::afterCommit);
        synchronizations.forEach(synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));

        verify(storageService).delete("old-key");
        verify(storageService, never()).delete("new-key");
    }

    @Test
    void deletesNewFileWhenTransactionRollsBack() {
        UserEntity user = user(image("old-key", "https://example.com/old.jpg"));
        MockMultipartFile image = profileImage();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(storageService.upload(image, "profile-img/")).thenReturn(uploadResult());
        TransactionSynchronizationManager.initSynchronization();

        userService.updateUser(1L, null, image);

        TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(storageService).delete("new-key");
        verify(storageService, never()).delete("old-key");
    }

    private UserEntity user(UserImageEntity image) {
        return UserEntity.builder()
                .name("name")
                .nickname("nickname")
                .userImageEntity(image)
                .build();
    }

    private UserImageEntity image(String fileKey, String imagePath) {
        return UserImageEntity.builder()
                .imageName("image.jpg")
                .imagePath(imagePath)
                .fileKey(fileKey)
                .fileSize(10L)
                .build();
    }

    private MockMultipartFile profileImage() {
        return new MockMultipartFile(
                "image",
                "new.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );
    }

    private FileUploadResult uploadResult() {
        return FileUploadResult.builder()
                .storedFileName("new.jpg")
                .fileKey("new-key")
                .fileUrl("https://example.com/new.jpg")
                .fileSize(3L)
                .build();
    }
}
