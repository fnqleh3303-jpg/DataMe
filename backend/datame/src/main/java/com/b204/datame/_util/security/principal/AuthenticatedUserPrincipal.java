package com.b204.datame._util.security.principal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;

import java.util.*;

@Getter
public class AuthenticatedUserPrincipal implements OAuth2AuthenticatedPrincipal  {
    private final Long userId;
    @Getter
    private final String email;
    /*
     * JWT의 전체 Claim을 보관합니다.
     *
     * 예:
     * sub, email, roles, iss, iat, exp
     */
    private final Map<String, Object> attributes;

    private final Collection<? extends GrantedAuthority> authorities;

    public AuthenticatedUserPrincipal(
            Long userId,
            String email,
            Map<String, Object> attributes,
            Collection<? extends GrantedAuthority> authorities
    ) {
        this.userId = Objects.requireNonNull(
                userId,
                "userId must not be null"
        );

        this.email = email;

        this.attributes = Map.copyOf(
                new LinkedHashMap<>(attributes)
        );

        this.authorities = List.copyOf(authorities);
    }

    /*
     * userId를 반환
     */
    @Override
    public String getName() {
        return userId.toString();
    }

    /*
     * OAuth2AuthenticatedPrincipal이 요구하는 메서드입니다.
     * JWT Claim 전체를 반환합니다.
     */
    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    /*
     * Spring Security 권한 목록입니다.
     *
     * 예:
     * ROLE_USER
     * ROLE_ADMIN
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }
}
