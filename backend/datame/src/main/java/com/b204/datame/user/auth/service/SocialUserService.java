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
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class SocialUserService {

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
        String nickname = userInfo.nickname();
        UserEntity user = UserEntity.builder()
                .name(userInfo.nickname())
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

}
