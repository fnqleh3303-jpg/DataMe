package com.b204.datame._util.security.converter;

import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

@Component
public class DataMeJwtPrincipalConverter implements Converter<Jwt, OAuth2AuthenticatedPrincipal> {
    private final JwtGrantedAuthoritiesConverter authoritiesConverter;

    public DataMeJwtPrincipalConverter() {
        this.authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        /*
         * JWT의 roles Claim을 권한으로 사용합니다.
         */
        this.authoritiesConverter
                .setAuthoritiesClaimName("roles");

        /*
         * USER  → ROLE_USER
         * ADMIN → ROLE_ADMIN
         */
        this.authoritiesConverter
                .setAuthorityPrefix("ROLE_");
    }

    @Override
    public OAuth2AuthenticatedPrincipal convert(Jwt jwt) {
        Long userId = parseUserId(jwt);

        String email =
                jwt.getClaimAsString("email");

        Collection<GrantedAuthority> authorities =
                authoritiesConverter.convert(jwt);

        if (authorities == null) {
            authorities = List.of();
        }

        return new AuthenticatedUserPrincipal(
                userId,
                email,
                jwt.getClaims(),
                authorities
        );
    }

    private Long parseUserId(Jwt jwt) {
        String subject = jwt.getSubject();

        if (subject == null || subject.isBlank()) {
            throw new InvalidBearerTokenException(
                    "JWT subject가 존재하지 않습니다."
            );
        }

        try {
            return Long.valueOf(subject);
        } catch (NumberFormatException exception) {
            throw new InvalidBearerTokenException(
                    "JWT subject가 올바른 userId 형식이 아닙니다.",
                    exception
            );
        }
    }
}
