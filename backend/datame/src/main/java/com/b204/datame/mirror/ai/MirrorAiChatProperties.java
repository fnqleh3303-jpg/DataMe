package com.b204.datame.mirror.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * 나와의 AI 채팅에서 FastAPI를 호출하고 그 응답을 다시 스트리밍할 때 쓰는 설정이다.
 *
 * <p>readTimeout은 응답 헤더까지의 대기 시간이고, streamTimeout은 첫 토큰부터 done까지
 * 브라우저 연결을 열어둘 총 시간이다. 답변 하나가 끝나기 전에 만료되면 화면이 중간에 끊긴다.</p>
 */
@Validated
@ConfigurationProperties(prefix = "datame.mirror.ai")
public record MirrorAiChatProperties(
        @NotBlank String baseUrl,
        @NotBlank String apiKey,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        @NotNull Duration streamTimeout,

        // 스레드 하나가 답변 하나를 끝까지 소비하므로 이 값이 동시 생성 수의 상한이다.
        int maxConcurrentStreams
) {

    public MirrorAiChatProperties {
        requirePositive(connectTimeout, "connectTimeout");
        requirePositive(readTimeout, "readTimeout");
        requirePositive(streamTimeout, "streamTimeout");

        // 응답 헤더를 기다리는 시간이 전체 스트림 예산보다 길면 만료 순서가 뒤집힌다.
        if (readTimeout.compareTo(streamTimeout) > 0) {
            throw new IllegalArgumentException("readTimeout must not be longer than streamTimeout.");
        }
        if (maxConcurrentStreams <= 0) {
            throw new IllegalArgumentException("maxConcurrentStreams must be positive.");
        }
    }

    private static void requirePositive(Duration value, String field) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(field + " must be positive.");
        }
    }
}
