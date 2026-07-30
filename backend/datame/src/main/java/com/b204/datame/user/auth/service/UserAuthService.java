package com.b204.datame.user.auth.service;

import com.b204.datame._util.config.EmailVerificationProperties;
import com.b204.datame._util.crypto.UserDataKeyGenerator;
import com.b204.datame._util.security.JwtTokenProvider;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserExepction;
import com.b204.datame.user.auth.dto.req.CodeRequestDto;
import com.b204.datame.user.auth.dto.req.EmailRequestDto;
import com.b204.datame.user.auth.dto.req.LoginRequestDto;
import com.b204.datame.user.auth.dto.req.SignUpRequestDto;
import com.b204.datame.user.auth.dto.res.AuthTokenResult;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserLoginType;
import com.b204.datame.user.domain.UserPrincipal;
import com.b204.datame.user.domain.UserRoleType;
import com.b204.datame.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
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
public class UserAuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final EmailVerificationProperties emailVerificationProperties;
    private final UserRepository userRepository;
    // email 관련
    private final EmailSender emailSender;
    private final EmailVerificationCodeStore verificationCodeStore;
    
    // jwt 관련
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthenticationManager authenticationManager;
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
        userRepository.save(user);
    }

    @Transactional
    public void sendEmailVerificationCode(EmailRequestDto emailRequestDto) {
        String email = emailRequestDto.getEmail();
        if (userRepository.existsByEmail(email)) {
            throw new UserExepction(UserErrorCode.DUPLICATE_EMAIL_ADDRESS);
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
            verificationCodeStore.delete(email);
            throw new UserExepction(UserErrorCode.FAILED_SEND_EMAIL);
        }
    }

    @Transactional
    public void confirmEmailVerificationCode(CodeRequestDto codeRequestDto) {
        String email = codeRequestDto.getEmail();
        String code = codeRequestDto.getCode();

        String savedCode = verificationCodeStore.find(email).orElseThrow(
                () -> new UserExepction(UserErrorCode.EMAIL_CODE_MISMATCH)
        );

        if (!savedCode.equals(code)) {
            throw new UserExepction(UserErrorCode.EMAIL_CODE_MISMATCH);
        }

        verificationCodeStore.delete(email);
    }

    @Transactional
    public AuthTokenResult login(LoginRequestDto loginRequestDto) {
        Authentication authenticationRequest = UsernamePasswordAuthenticationToken
                .unauthenticated(loginRequestDto.getEmail(), loginRequestDto.getPassword());

        try {
            Authentication authentication = authenticationManager.authenticate(authenticationRequest);
            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
            return issueTokens(principal);
        } catch (AuthenticationException exception) {
            throw new UserExepction(UserErrorCode.INVALID_LOGIN_CREDENTIALS);
        }
    }

    @Transactional
    public AuthTokenResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UserExepction(UserErrorCode.INVALID_REFRESH_TOKEN);
        }

        Long userId = refreshTokenService.findUserId(refreshToken)
                .orElseThrow(() -> new UserExepction(UserErrorCode.INVALID_REFRESH_TOKEN));

        refreshTokenService.delete(refreshToken);

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserExepction(UserErrorCode.INVALID_REFRESH_TOKEN));

        return issueTokens(UserPrincipal.from(user));
    }
    

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        refreshTokenService.delete(refreshToken);
    }


    private AuthTokenResult issueTokens(UserPrincipal principal) {
        return AuthTokenResult.builder()
                .accessToken(jwtTokenProvider.createAccessToken(principal))
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getAccessTokenExpiresInSeconds())
                .userId(principal.getUserId())
                .refreshToken(refreshTokenService.issue(principal.getUserId()))
                .build();
    }

    private String generateVerificationCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < emailVerificationProperties.codeLength(); i++) {
            code.append(SECURE_RANDOM.nextInt(10));
        }
        return code.toString();
    }
}
