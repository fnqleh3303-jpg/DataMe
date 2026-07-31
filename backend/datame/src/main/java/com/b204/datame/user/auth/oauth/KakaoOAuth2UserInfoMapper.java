package com.b204.datame.user.auth.oauth;

import com.b204.datame.user.domain.SocialLoginPlatform;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class KakaoOAuth2UserInfoMapper implements SocialOAuth2UserInfoMapper {

    @Override
    public SocialLoginPlatform getPlatform() {
        return SocialLoginPlatform.KAKAO;
    }

    @Override
    public SocialOAuth2UserInfo map(Map<String, Object> attributes) {
        Object id = attributes.get("id");
        if (id == null) {
            throw invalidUserInfo();
        }

        Map<String, Object> properties = nestedMap(attributes.get("properties"));
        return new SocialOAuth2UserInfo(
                id.toString(),
                stringValue(properties.get("nickname")),
                stringValue(properties.get("profile_image"))
        );
    }

    private Map<String, Object> nestedMap(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, nestedValue) -> {
            if (key instanceof String stringKey) {
                result.put(stringKey, nestedValue);
            }
        });
        return result;
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private OAuth2AuthenticationException invalidUserInfo() {
        return new OAuth2AuthenticationException(
                new OAuth2Error("invalid_user_info"),
                "소셜 사용자 식별자가 존재하지 않습니다."
        );
    }
}
