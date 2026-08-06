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
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    private static final String KEY_PREFIX = "refresh-token:";
    private static final String USER_INDEX_KEY_PREFIX = "refresh-token:user:";
    private static final String REVOKED_USER_KEY_PREFIX = "refresh-token:revoked-user:";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTE_LENGTH = 64;

    private final StringRedisTemplate redisTemplate;
    private final RefreshTokenProperties refreshTokenProperties;
    
    //  refresh token 발급
    public String issue(Long userId) {
        String refreshToken = generateToken();
        String tokenKey = createKey(refreshToken);
        String userIndexKey = createUserIndexKey(userId);
        redisTemplate.opsForValue().set(
                tokenKey,
                String.valueOf(userId),
                refreshTokenProperties.expires()
        );
        redisTemplate.opsForSet().add(userIndexKey, tokenKey);
        redisTemplate.expire(userIndexKey, refreshTokenProperties.expires());
        return refreshToken;
    }
    
    // refresh token으로 userId 검색
    public Optional<Long> findUserId(String refreshToken) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(createKey(refreshToken)))
                .map(Long::valueOf)
                .filter(userId -> !Boolean.TRUE.equals(
                        redisTemplate.hasKey(createRevokedUserKey(userId))
                ));
    }
    
    // refresh token 삭제
    public void delete(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }

        String tokenKey = createKey(refreshToken);
        String userId = redisTemplate.opsForValue().get(tokenKey);
        redisTemplate.delete(tokenKey);
        if (userId != null) {
            redisTemplate.opsForSet().remove(
                    createUserIndexKey(Long.valueOf(userId)),
                    tokenKey
            );
        }
    }

    public void revokeAllByUserId(Long userId) {
        String userIndexKey = createUserIndexKey(userId);
        Set<String> tokenKeys = redisTemplate.opsForSet().members(userIndexKey);
        if (tokenKeys != null && !tokenKeys.isEmpty()) {
            redisTemplate.delete(tokenKeys);
        }
        redisTemplate.delete(userIndexKey);
        redisTemplate.opsForValue().set(
                createRevokedUserKey(userId),
                "1",
                refreshTokenProperties.expires()
        );
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String createKey(String refreshToken) {
        return KEY_PREFIX + hash(refreshToken);
    }

    private String createUserIndexKey(Long userId) {
        return USER_INDEX_KEY_PREFIX + requirePositiveUserId(userId);
    }

    private String createRevokedUserKey(Long userId) {
        return REVOKED_USER_KEY_PREFIX + requirePositiveUserId(userId);
    }

    private Long requirePositiveUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("userId는 양수여야 합니다.");
        }
        return userId;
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
