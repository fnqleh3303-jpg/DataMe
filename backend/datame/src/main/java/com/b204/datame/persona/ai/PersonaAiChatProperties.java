package com.b204.datame.persona.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * 친구 AI 대화에서 FastAPI를 호출하고 그 응답을 다시 스트리밍할 때 쓰는 설정이다.
 *
 * <p>{@code readTimeout}은 응답 헤더까지의 대기 시간이다. FastAPI가 첫 토큰을 당겨 본 뒤 200을
 * 주므로 임베딩, Qdrant 검색, LLM 첫 토큰까지의 시간이 모두 여기 포함된다. 친구 AI는 지식·말투를
 * 각각 검색하고 결과가 없으면 관계 필터를 빼고 재검색하므로 mirror보다 첫 토큰이 늦을 수 있다.</p>
 *
 * <p>{@code streamTimeout}은 첫 토큰부터 done까지 방문자 연결을 열어둘 총 시간이다. 답변 하나가
 * 끝나기 전에 만료되면 화면이 중간에 끊긴다.</p>
 *
 * <p>mirror와 설정을 나눠 두는 이유는 두 흐름의 응답 특성과 동시 사용량이 다르기 때문이다.
 * 공유 링크로 들어오는 방문자 트래픽이 몰려도 나와의 AI 동시 생성 한도를 잠식하지 않는다.</p>
 */
@Validated
@ConfigurationProperties(prefix = "datame.persona.ai")
public record PersonaAiChatProperties(
        @NotBlank String baseUrl,
        @NotBlank String apiKey,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        @NotNull Duration streamTimeout,

        // 스레드 하나가 답변 하나를 끝까지 소비하므로 이 값이 동시 생성 수의 상한이다.
        int maxConcurrentStreams
) {

    public PersonaAiChatProperties {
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
