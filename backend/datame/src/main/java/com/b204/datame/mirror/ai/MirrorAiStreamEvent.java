package com.b204.datame.mirror.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * FastAPI가 SSE data로 보내는 이벤트 한 건이다.
 *
 * <p>이벤트 이름 대신 본문의 {@code type}으로 종류를 구분한다. done에 함께 오는 {@code usage}는
 * 클라이언트 계약에 넣지 않으므로 무시한다.</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MirrorAiStreamEvent(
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
