package com.b204.datame.persona.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * FastAPI가 SSE data로 보내는 이벤트 한 건이다.
 *
 * <p>SSE 이벤트 이름을 쓰지 않고 본문의 {@code type}으로 종류를 구분한다. 계약이 정의한 값은
 * token, done, error 셋이다.</p>
 *
 * <p>done에 함께 오는 {@code usage}는 클라이언트 계약에 넣지 않으므로 필드를 두지 않고 무시한다.
 * 0802 문서에 있던 {@code sentence} 이벤트와 {@code masked}, {@code retrievedCount},
 * {@code usedFallback} 필드는 폐기됐다. 알 수 없는 필드가 늘어나도 파싱이 깨지지 않도록
 * {@code ignoreUnknown}을 켜 둔다.</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PersonaAiStreamEvent(
        String type,
        String delta,
        String content,
        String errorCode,
        String message
) {

    public static final String TYPE_TOKEN = "token";
    public static final String TYPE_DONE = "done";
    public static final String TYPE_ERROR = "error";
}
