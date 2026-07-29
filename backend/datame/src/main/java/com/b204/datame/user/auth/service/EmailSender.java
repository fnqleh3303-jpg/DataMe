package com.b204.datame.user.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EmailSender {
    private final JavaMailSender mailSender;
    @Value("${spring.mail.username}")
    private String senderEmail;

    public void sendVerificationCode(
            String recipientEmail,
            String verificationCode,
            long expirationMinutes
    ) {
        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(recipientEmail);
        message.setSubject("[DataMe] 이메일 인증코드 안내");
        message.setText("""
                DataMe 이메일 인증코드는 다음과 같습니다.

                인증코드: %s

                인증코드는 %d분 동안 유효합니다.
                본인이 요청하지 않았다면 이 메일을 무시해 주세요.
                """.formatted(
                verificationCode,
                expirationMinutes
        ));

        mailSender.send(message);
    }
}
