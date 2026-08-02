package com.b204.datame.mirror.redis;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * 나와의 AI 채팅 Redis 저장소의 보존 기간과 임대 설정이다.
 *
 * <p>활성 생성 키는 갱신 가능한 임대로 사용한다. 생성 상태·멱등성·이벤트 키는
 * 재시도와 SSE 재생에 필요한 기간 동안 보존한다.</p>
 */
@Validated
@ConfigurationProperties(prefix = "datame.mirror.redis")
public record MirrorRedisProperties(
        @NotNull Duration activeGenerationTtl,
        @NotNull Duration generationRetention,
        @NotNull Duration eventRetention,
        @NotNull Duration idempotencyTtl,
        @NotNull Duration cancellationTtl,
        @Min(1) @Max(1000) int maxEventPageSize
) {

    public MirrorRedisProperties {
        requirePositive(activeGenerationTtl, "activeGenerationTtl");
        requirePositive(generationRetention, "generationRetention");
        requirePositive(eventRetention, "eventRetention");
        requirePositive(idempotencyTtl, "idempotencyTtl");
        requirePositive(cancellationTtl, "cancellationTtl");
    }

    private static void requirePositive(Duration value, String field) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(field + " must be positive.");
        }
    }
}
