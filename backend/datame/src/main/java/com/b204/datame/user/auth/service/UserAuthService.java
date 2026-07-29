package com.b204.datame.user.auth.service;

import com.b204.datame._util.config.EmailVerificationProperties;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserExepction;
import com.b204.datame.user.auth.dto.req.CodeRequestDto;
import com.b204.datame.user.auth.dto.req.EmailRequestDto;
import com.b204.datame.user.auth.dto.req.LoginRequestDto;
import com.b204.datame.user.auth.dto.req.SignUpRequestDto;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserLoginType;
import com.b204.datame.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class UserAuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final EmailVerificationProperties emailVerificationProperties;
    private final UserRepository userRepository;
    private final EmailSender emailSender;
    private final EmailVerificationCodeStore verificationCodeStore;

    // 암호화
    private final PasswordEncoder passwordEncoder;
    // 회원가입
    @Transactional
    public void signUp(SignUpRequestDto signUpRequestDto) {
        UserEntity user = UserEntity.builder()
                .name(signUpRequestDto.getName())
                .nickname(signUpRequestDto.getNickname())
                .email(signUpRequestDto.getEmail())
                .password(passwordEncoder.encode(signUpRequestDto.getPassword()))
                .loginType(UserLoginType.LOCAL)
                .build();
        userRepository.save(user);
    }

    // 이메일 인증코드 전송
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
    
    // 이메일 인증코드 확인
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

    // 로그인
    public Long login(LoginRequestDto loginRequestDto) {
        // 이메일 존재 확인
        UserEntity user = userRepository.findByEmail(loginRequestDto.getEmail())
                .orElseThrow(() -> new UserExepction(UserErrorCode.NOT_EXISTS_EMAIL));
        // 비밀번호 일치 확인
        if(!passwordEncoder.matches(loginRequestDto.getPassword(), user.getPassword()))
            throw new UserExepction(UserErrorCode.PASSWORD_MISMATCH);

        return user.getUserId();
    }
    
    
    ////////////////////////////////////////////////////////
    // 인증코드 생성
    private String generateVerificationCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < emailVerificationProperties.codeLength(); i++) {
            code.append(SECURE_RANDOM.nextInt(10));
        }
        return code.toString();
    }
}
