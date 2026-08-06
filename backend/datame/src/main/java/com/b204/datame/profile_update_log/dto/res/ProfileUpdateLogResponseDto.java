package com.b204.datame.profile_update_log.dto.res;

import com.b204.datame.profile_update_log.domain.ProfileUpdateLogEntity;
import com.b204.datame.user.domain.UserEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
public class ProfileUpdateLogResponseDto {
    private Long profileUpdateLogId;
    private Long userId;
    private String userImageUrl;
    private String name;
    private Long relationId;
    private String log;
    private LocalDateTime createdAt;

    public static ProfileUpdateLogResponseDto from(ProfileUpdateLogEntity entity) {
        UserEntity user = entity.getUser();
        return new ProfileUpdateLogResponseDto(entity.getProfileUpdateLogId(),
                user.getUserId(),
                user.getUserImageEntity() != null ? user.getUserImageEntity().getImagePath() : null,
                user.getName(),
                entity.getRelation().getId(),
                entity.getLog(),
                entity.getCreatedAt());
    }
}
