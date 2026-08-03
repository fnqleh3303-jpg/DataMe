package com.b204.datame.user.domain;

import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;

import java.util.Arrays;

public enum SocialLoginPlatform {
    KAKAO,
    NAVER,
    GOOGLE;

    public static SocialLoginPlatform from(String provider) {
        return Arrays.stream(values())
                .filter(platform -> platform.name().equalsIgnoreCase(provider))
                .findFirst()
                .orElseThrow(() -> new UserException(UserErrorCode.UNSUPPORTED_OAUTH_PROVIDER));
    }
}
