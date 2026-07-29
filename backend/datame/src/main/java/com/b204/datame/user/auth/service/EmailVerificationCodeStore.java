package com.b204.datame.user.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

@Component
@RequiredArgsConstructor

public class EmailVerificationCodeStore {
    private static final String KEY_PREFIX =
            "email-verification:signup:";

    private final StringRedisTemplate redisTemplate;

    public void save(
            String email,
            String code,
            Duration expiration
    ) {
        redisTemplate.opsForValue().set(
                createKey(email),
                code,
                expiration
        );
    }

    public Optional<String> find(String email) {
        String code = redisTemplate.opsForValue().get(
                createKey(email)
        );

        return Optional.ofNullable(code);
    }

    public void delete(String email) {
        redisTemplate.delete(createKey(email));
    }

    private String createKey(String email) {
        return KEY_PREFIX + normalizeEmail(email);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
