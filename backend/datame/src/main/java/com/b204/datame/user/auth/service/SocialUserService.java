package com.b204.datame.user.auth.service;

import com.b204.datame._util.crypto.UserDataKeyGenerator;
import com.b204.datame.settings.domain.SettingsEntity;
import com.b204.datame.user.auth.oauth.SocialOAuth2UserInfo;
import com.b204.datame.user.domain.SocialLoginEntity;
import com.b204.datame.user.domain.SocialLoginPlatform;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserLoginType;
import com.b204.datame.user.domain.UserRoleType;
import com.b204.datame.user.repository.SocialLoginRepository;
import com.b204.datame.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SocialUserService {

    private static final int NICKNAME_MAX_LENGTH = 40;
    private static final int NICKNAME_SUFFIX_LENGTH = 16;
    private static final String DEFAULT_SOCIAL_NAME = "소셜 사용자";

    private final SocialLoginRepository socialLoginRepository;
    private final UserRepository userRepository;
    private final UserDataKeyGenerator userDataKeyGenerator;

    @Transactional
    public UserEntity findOrCreate(
            SocialLoginPlatform platform,
            SocialOAuth2UserInfo userInfo
    ) {
        return socialLoginRepository
                .findByPlatformAndPlatformId(platform, userInfo.platformId())
                .map(SocialLoginEntity::getUser)
                .orElseGet(() -> createSocialUser(platform, userInfo));
    }

    private UserEntity createSocialUser(
            SocialLoginPlatform platform,
            SocialOAuth2UserInfo userInfo
    ) {
        String socialName = normalizeSocialName(userInfo.nickname());
        String nickname = generateUniqueNickname(socialName);
        UserEntity user = UserEntity.builder()
                .name(truncateByCodePoint(socialName, NICKNAME_MAX_LENGTH))
                .nickname(nickname)
                .email(null)
                .password(null)
                .userImageEntity(null)
                .loginType(UserLoginType.SOCIAL)
                .wrappedAesKey(userDataKeyGenerator.generateWrappedAesKey())
                .role(UserRoleType.USER)
                .build();

        user.setSettings(SettingsEntity.builder()
                .allAlertPermission(true)
                .analysisAlert(true)
                .chatAlert(true)
                .profileVisitAlert(true)
                .build());

        user.addSocialLogin(SocialLoginEntity.builder()
                .user(user)
                .platform(platform)
                .platformId(userInfo.platformId())
                .build());

        return userRepository.save(user);
    }

    private String generateUniqueNickname(String socialName) {
        String suffix;
        String nickname;

        do {
            suffix = "_" + UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, NICKNAME_SUFFIX_LENGTH);
            nickname = truncateByCodePoint(
                    socialName,
                    NICKNAME_MAX_LENGTH - suffix.length()
            ) + suffix;
        } while (userRepository.existsByNickname(nickname));

        return nickname;
    }

    private String normalizeSocialName(String nickname) {
        return StringUtils.hasText(nickname)
                ? nickname.strip()
                : DEFAULT_SOCIAL_NAME;
    }

    private String truncateByCodePoint(String value, int maxLength) {
        int codePointCount = value.codePointCount(0, value.length());
        if (codePointCount <= maxLength) {
            return value;
        }

        int endIndex = value.offsetByCodePoints(0, maxLength);
        return value.substring(0, endIndex);
    }

}
