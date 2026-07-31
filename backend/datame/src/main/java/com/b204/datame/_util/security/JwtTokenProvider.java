package com.b204.datame._util.security;

import com.b204.datame._util.config.JwtProperties;
import com.b204.datame.user.domain.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {
    private final JwtProperties jwtProperties;
    private final JwtEncoder jwtEncoder;

    private static final JwsHeader JWT_HEADER =
            JwsHeader.with(MacAlgorithm.HS256)
                    .type("AT+JWT")
                    .build();

    private String encodeWithHeader(JwtClaimsSet claims) {
        return jwtEncoder.encode(
                JwtEncoderParameters.from(JWT_HEADER, claims)
        ).getTokenValue();
    }

    public String createAccessToken(UserPrincipal user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(jwtProperties.accessTokenExpires());

        JwtClaimsSet.Builder claimsBuilder = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(user.getUserId().toString())
                .claim("roles", user.getAuthorities().stream()
                        .map(authority -> authority.getAuthority().replaceFirst("^ROLE_", ""))
                        .toList());

        if (user.getUsername() != null) {
            claimsBuilder.claim("email", user.getUsername());
        }

        JwtClaimsSet claims = claimsBuilder.build();

        return encodeWithHeader(claims);
//        return jwtEncoder.encode(
//                JwtEncoderParameters.from(claims)
//        ).getTokenValue();
    }

    public long getAccessTokenExpiresInSeconds() {
        return jwtProperties.accessTokenExpires().toSeconds();
    }
}
