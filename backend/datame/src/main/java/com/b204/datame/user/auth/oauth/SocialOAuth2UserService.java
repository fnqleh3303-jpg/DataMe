package com.b204.datame.user.auth.oauth;

import com.b204.datame.user.auth.service.SocialUserService;
import com.b204.datame.user.domain.SocialLoginPlatform;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SocialOAuth2UserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    private final List<SocialOAuth2UserInfoMapper> userInfoMappers;
    private final SocialUserService socialUserService;
    private final DefaultOAuth2UserService delegate = new DefaultOAuth2UserService();

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oauth2User = delegate.loadUser(userRequest);
        SocialLoginPlatform platform = SocialLoginPlatform.from(
                userRequest.getClientRegistration().getRegistrationId()
        );
        SocialOAuth2UserInfo userInfo = getMapper(platform).map(oauth2User.getAttributes());
        UserEntity user = socialUserService.findOrCreate(platform, userInfo);

        return new SocialOAuth2User(oauth2User, UserPrincipal.from(user));
    }

    private SocialOAuth2UserInfoMapper getMapper(SocialLoginPlatform platform) {
        return userInfoMappers.stream()
                .filter(mapper -> mapper.getPlatform() == platform)
                .findFirst()
                .orElseThrow(() -> new OAuth2AuthenticationException(
                        new OAuth2Error("unsupported_provider"),
                        "지원하지 않는 소셜 로그인입니다."
                ));
    }
}
