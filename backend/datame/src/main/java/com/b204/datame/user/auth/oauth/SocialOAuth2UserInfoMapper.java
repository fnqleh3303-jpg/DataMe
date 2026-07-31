package com.b204.datame.user.auth.oauth;

import com.b204.datame.user.domain.SocialLoginPlatform;

import java.util.Map;

public interface SocialOAuth2UserInfoMapper {

    SocialLoginPlatform getPlatform();

    SocialOAuth2UserInfo map(Map<String, Object> attributes);
}
