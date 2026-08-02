package com.b204.datame.user.account.dto.res;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UserInfoResponseDto {
    private String userImageUrl;
    private String name;
    private String nickname;
}
