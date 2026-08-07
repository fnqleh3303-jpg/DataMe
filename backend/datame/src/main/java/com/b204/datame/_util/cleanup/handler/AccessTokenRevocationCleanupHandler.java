package com.b204.datame._util.cleanup.handler;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;
import com.b204.datame.user.auth.service.AccessTokenRevocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccessTokenRevocationCleanupHandler implements StorageCleanupHandler {

    private final AccessTokenRevocationService accessTokenRevocationService;

    @Override
    public StorageCleanupTaskType supports() {
        return StorageCleanupTaskType.ACCESS_TOKEN_REVOCATION;
    }

    @Override
    public void cleanup(StorageCleanupTaskEntity task) {
        accessTokenRevocationService.revokeAllByUserId(requireMatchingUserId(task));
    }

    private long requireMatchingUserId(StorageCleanupTaskEntity task) {
        Long userId = task.getUserId();
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("ACCESS_TOKEN_REVOCATION cleanup에는 userId가 필요합니다.");
        }

        try {
            long targetUserId = Long.parseLong(task.getTarget());
            if (targetUserId <= 0 || targetUserId != userId) {
                throw new IllegalArgumentException(
                        "ACCESS_TOKEN_REVOCATION cleanup의 userId와 target이 일치해야 합니다."
                );
            }
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "ACCESS_TOKEN_REVOCATION cleanup target은 양의 정수여야 합니다.",
                    exception
            );
        }
        return userId;
    }
}
