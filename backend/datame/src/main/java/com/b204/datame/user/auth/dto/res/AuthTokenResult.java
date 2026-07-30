package com.b204.datame.user.auth.dto.res;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AuthTokenResult {
    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private Long userId;
    private String refreshToken;

    public LoginResponseDto toLoginResponse() {
        return LoginResponseDto.builder()
                .accessToken(accessToken)
                .tokenType(tokenType)
                .expiresIn(expiresIn)
                .userId(userId)
                .build();
    }
}
