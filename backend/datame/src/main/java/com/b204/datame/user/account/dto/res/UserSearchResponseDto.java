package com.b204.datame.user.account.dto.res;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UserSearchResponseDto {
    private Long userId;
    private String userImageUrl;
    private String name;
    private String nickname;
}
