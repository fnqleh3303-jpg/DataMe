package com.b204.datame.user.auth.service;

import com.b204.datame._util.config.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccessTokenRevocationService {
    private static final String REVOKED_USER_KEY_PREFIX = "access-token:revoked-user:";

    private final StringRedisTemplate redisTemplate;
    private final JwtProperties jwtProperties;

    public void revokeAllByUserId(Long userId) {
        redisTemplate.opsForValue().set(
                createKey(userId),
                "1",
                jwtProperties.accessTokenExpires()
        );
    }

    public boolean isRevoked(Long userId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(createKey(userId)));
    }

    private String createKey(Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("userId는 양수여야 합니다.");
        }
        return REVOKED_USER_KEY_PREFIX + userId;
    }
}
