package com.b204.datame.user.auth.oauth;

import com.b204.datame.user.domain.UserPrincipal;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Collection;
import java.util.Map;

@Getter
public class SocialOAuth2User implements OAuth2User {

    private final OAuth2User delegate;
    private final UserPrincipal userPrincipal;

    public SocialOAuth2User(OAuth2User delegate, UserPrincipal userPrincipal) {
        this.delegate = delegate;
        this.userPrincipal = userPrincipal;
    }

//    public UserPrincipal getUserPrincipal() {
//        return userPrincipal;
//    }

    @Override
    public Map<String, Object> getAttributes() {
        return delegate.getAttributes();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return userPrincipal.getAuthorities();
    }

    @Override
    public String getName() {
        return userPrincipal.getUserId().toString();
    }
}
