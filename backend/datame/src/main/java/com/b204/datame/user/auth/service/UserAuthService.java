package com.b204.datame.user.auth.service;

import com.b204.datame._util.config.EmailVerificationProperties;
import com.b204.datame._util.crypto.UserDataKeyGenerator;
import com.b204.datame.settings.domain.SettingsEntity;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import com.b204.datame.user.account.dto.req.NicknameRequestDto;
import com.b204.datame.user.auth.dto.req.CodeRequestDto;
import com.b204.datame.user.auth.dto.req.EmailRequestDto;
import com.b204.datame.user.auth.dto.req.LoginRequestDto;
import com.b204.datame.user.auth.dto.req.PasswordChangeRequestDto;
import com.b204.datame.user.auth.dto.req.SignUpRequestDto;
import com.b204.datame.user.auth.dto.res.AuthTokenResult;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserLoginType;
import com.b204.datame.user.domain.UserPrincipal;
import com.b204.datame.user.domain.UserRoleType;
import com.b204.datame.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserAuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String TEMPORARY_PASSWORD_CHARACTERS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%*";
    private static final int TEMPORARY_PASSWORD_LENGTH = 16;

    private final EmailVerificationProperties emailVerificationProperties;
    private final UserRepository userRepository;
    // email 관련
    private final EmailSender emailSender;
    private final EmailVerificationCodeStore verificationCodeStore;
    
    // jwt 관련
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final AuthTokenService authTokenService;
    private final RefreshTokenService refreshTokenService;

    // 암호화 관련
    private final UserDataKeyGenerator userDataKeyGenerator;
    @Value("${crypto.rsa.key-id}")
    private String wrappingKeyId;

    @Transactional
    public void signUp(SignUpRequestDto signUpRequestDto) {
        byte[] wrappedAesKey =
                userDataKeyGenerator.generateWrappedAesKey();

        UserEntity user = UserEntity.builder()
                .name(signUpRequestDto.getName())
                .nickname(signUpRequestDto.getNickname())
                .email(signUpRequestDto.getEmail())
                .password(passwordEncoder.encode(signUpRequestDto.getPassword()))
                .loginType(UserLoginType.LOCAL)
                .wrappedAesKey(wrappedAesKey)
                .role(UserRoleType.USER)
                .build();

        user.setSettings(createDefaultSettings());
        userRepository.save(user);

    }

    @Transactional
    public void sendEmailVerificationCode(EmailRequestDto emailRequestDto) {
        String email = emailRequestDto.getEmail();
        if (userRepository.existsByEmail(email)) {
            throw new UserException(UserErrorCode.DUPLICATE_EMAIL_ADDRESS);
        }

        String code = generateVerificationCode();
        verificationCodeStore.save(email, code, emailVerificationProperties.expires());

        try {
            emailSender.sendVerificationCode(
                    email,
                    code,
                    emailVerificationProperties.expires().toMinutes()
            );
        } catch (MailException exception) {
            log.warn("이메일 발송 실패.");
            log.warn(exception.getMessage());
            verificationCodeStore.delete(email);
            throw new UserException(UserErrorCode.FAILED_SEND_EMAIL);
        }
    }

    @Transactional
    public void confirmEmailVerificationCode(CodeRequestDto codeRequestDto) {
        String email = codeRequestDto.getEmail();
        String code = codeRequestDto.getCode();

        String savedCode = verificationCodeStore.find(email).orElseThrow(
                () -> new UserException(UserErrorCode.NOT_EXISTS_EMAIL)
        );

        if (!savedCode.equals(code)) {
            throw new UserException(UserErrorCode.EMAIL_CODE_MISMATCH);
        }

        verificationCodeStore.delete(email);
    }

    @Transactional
    public void nicknameValidation(NicknameRequestDto nicknameRequestDto) {
        String nickname = nicknameRequestDto.getNickname();
        if(userRepository.existsByNickname(nickname))
            throw new UserException(UserErrorCode.DUPLICATE_NICKNAME);
    }

    @Transactional
    public void resetPassword(EmailRequestDto emailRequestDto) {
        String email = emailRequestDto.getEmail();
        UserEntity user = userRepository.findByEmail(email)
                .filter(foundUser -> foundUser.getLoginType() == UserLoginType.LOCAL)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_EMAIL));

        String temporaryPassword = generateTemporaryPassword();
        user.setPassword(passwordEncoder.encode(temporaryPassword));

        try {
            emailSender.sendTemporaryPassword(email, temporaryPassword);
        } catch (MailException exception) {
            throw new UserException(UserErrorCode.FAILED_SEND_EMAIL);
        }
    }

    @Transactional
    public void changePassword(Long userId, PasswordChangeRequestDto requestDto) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));

        if (user.getPassword() == null
                || !passwordEncoder.matches(requestDto.getCurrentPassword(), user.getPassword())) {
            throw new UserException(UserErrorCode.PASSWORD_MISMATCH);
        }

        user.setPassword(passwordEncoder.encode(requestDto.getNewPassword()));
    }

    @Transactional
    public AuthTokenResult login(LoginRequestDto loginRequestDto) {
        Authentication authenticationRequest = UsernamePasswordAuthenticationToken
                .unauthenticated(loginRequestDto.getEmail(), loginRequestDto.getPassword());

        try {
            Authentication authentication = authenticationManager.authenticate(authenticationRequest);
            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
            return authTokenService.issue(principal);
        } catch (AuthenticationException exception) {
            throw new UserException(UserErrorCode.INVALID_LOGIN_CREDENTIALS);
        }
    }

    @Transactional
    public AuthTokenResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UserException(UserErrorCode.INVALID_REFRESH_TOKEN);
        }

        Long userId = refreshTokenService.findUserId(refreshToken)
                .orElseThrow(() -> new UserException(UserErrorCode.INVALID_REFRESH_TOKEN));

        refreshTokenService.delete(refreshToken);

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.INVALID_REFRESH_TOKEN));

        return authTokenService.issue(UserPrincipal.from(user));
    }
    

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        refreshTokenService.delete(refreshToken);
    }


    private String generateVerificationCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < emailVerificationProperties.codeLength(); i++) {
            code.append(SECURE_RANDOM.nextInt(10));
        }
        return code.toString();
    }


    private String generateTemporaryPassword() {
        StringBuilder password = new StringBuilder(TEMPORARY_PASSWORD_LENGTH);
        for (int i = 0; i < TEMPORARY_PASSWORD_LENGTH; i++) {
            int index = SECURE_RANDOM.nextInt(TEMPORARY_PASSWORD_CHARACTERS.length());
            password.append(TEMPORARY_PASSWORD_CHARACTERS.charAt(index));
        }
        return password.toString();
    }

    private SettingsEntity createDefaultSettings() {
        return SettingsEntity.builder()
                .allAlertPermission(true)
                .analysisAlert(true)
                .chatAlert(true)
                .followAlert(true)
                .publicRequestAlert(true)
                .build();
    }
}
