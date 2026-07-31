package com.b204.datame.user.auth.service;

import com.b204.datame._util.security.JwtTokenProvider;
import com.b204.datame.user.auth.dto.res.AuthTokenResult;
import com.b204.datame.user.domain.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthTokenService {

    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;

    public AuthTokenResult issue(UserPrincipal principal) {
        return AuthTokenResult.builder()
                .accessToken(jwtTokenProvider.createAccessToken(principal))
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getAccessTokenExpiresInSeconds())
                .userId(principal.getUserId())
                .refreshToken(refreshTokenService.issue(principal.getUserId()))
                .build();
    }
}
