package com.b204.datame._util.security;

import com.b204.datame.user.auth.service.AccessTokenRevocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RevokedUserJwtValidator implements OAuth2TokenValidator<Jwt> {
    private static final OAuth2Error REVOKED_TOKEN_ERROR = new OAuth2Error(
            "invalid_token",
            "탈퇴한 사용자의 Access Token입니다.",
            null
    );

    private final AccessTokenRevocationService revocationService;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Long userId;
        try {
            userId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException | NullPointerException exception) {
            return OAuth2TokenValidatorResult.failure(REVOKED_TOKEN_ERROR);
        }

        return revocationService.isRevoked(userId)
                ? OAuth2TokenValidatorResult.failure(REVOKED_TOKEN_ERROR)
                : OAuth2TokenValidatorResult.success();
    }
}
