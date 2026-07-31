package com.b204.datame.user.domain;

import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserExepction;

import java.util.Arrays;

public enum SocialLoginPlatform {
    KAKAO,
    NAVER,
    GOOGLE;

    public static SocialLoginPlatform from(String provider) {
        return Arrays.stream(values())
                .filter(platform -> platform.name().equalsIgnoreCase(provider))
                .findFirst()
                .orElseThrow(() -> new UserExepction(UserErrorCode.UNSUPPORTED_OAUTH_PROVIDER));
    }
}
