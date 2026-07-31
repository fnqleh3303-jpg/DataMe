package com.b204.datame.user.auth.oauth;

public record SocialOAuth2UserInfo(
        String platformId,
        String nickname,
        String profileImageUrl
) {
}
