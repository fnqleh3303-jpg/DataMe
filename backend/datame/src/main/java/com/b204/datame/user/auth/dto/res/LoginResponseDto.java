package com.b204.datame.user.auth.dto.res;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LoginResponseDto {
    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private Long userId;
}
