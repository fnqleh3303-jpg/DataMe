package com.b204.datame.user.auth.service;

import com.b204.datame._util.config.RefreshTokenProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    private static final String KEY_PREFIX = "refresh-token:";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTE_LENGTH = 64;

    private final StringRedisTemplate redisTemplate;
    private final RefreshTokenProperties refreshTokenProperties;
    
    //  refresh token 발급
    public String issue(Long userId) {
        String refreshToken = generateToken();
        redisTemplate.opsForValue().set(
                createKey(refreshToken),
                String.valueOf(userId),
                refreshTokenProperties.expires()
        );
        return refreshToken;
    }
    
    // refresh token으로 userId 검색
    public Optional<Long> findUserId(String refreshToken) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(createKey(refreshToken)))
                .map(Long::valueOf);
    }
    
    // refresh token 삭제
    public void delete(String refreshToken) {
        redisTemplate.delete(createKey(refreshToken));
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String createKey(String refreshToken) {
        return KEY_PREFIX + hash(refreshToken);
    }

    private String hash(String refreshToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(refreshToken.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is not available", exception);
        }
    }
}
