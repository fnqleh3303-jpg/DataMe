package com.b204.datame.user.account.dto.res;

import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserImageEntity;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UserSearchResponseDto {
    private Long userId;
    private String userImageUrl;
    private String name;
    private String nickname;

    public static UserSearchResponseDto from(UserEntity userEntity) {
        UserImageEntity userImageEntity = userEntity.getUserImageEntity();
        return UserSearchResponseDto.builder()
                .userId(userEntity.getUserId())
                .userImageUrl(userImageEntity != null ? userImageEntity.getImagePath() : null)
                .name(userEntity.getName())
                .nickname(userEntity.getNickname())
                .build();
    }
}
