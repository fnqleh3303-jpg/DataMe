package com.b204.datame.persona.redis;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * 친구 AI 대화 Redis 저장소의 임대·보존 설정이다.
 *
 * <p>메시지 STREAM에는 만료를 두지 않는다. 대화 상세(PERSONA-005)가 메시지를 다시 읽어야 하고,
 * 삭제는 브랜치 3의 명시적 삭제로만 일어난다. 여기 있는 두 값은 진행 중인 생성과 재시도 판정에만
 * 쓰이는 임시 키의 수명이다.</p>
 */
@Validated
@ConfigurationProperties(prefix = "datame.persona.redis")
public record PersonaRedisProperties(
        @NotNull Duration activeGenerationTtl,
        @NotNull Duration idempotencyTtl
) {

    public PersonaRedisProperties {
        requirePositive(activeGenerationTtl, "activeGenerationTtl");
        requirePositive(idempotencyTtl, "idempotencyTtl");
    }

    private static void requirePositive(Duration value, String field) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(field + " must be positive.");
        }
    }
}
