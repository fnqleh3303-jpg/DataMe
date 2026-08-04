package com.b204.datame.mirror.dto.res;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 클라이언트로 내보내는 SSE data payload다.
 *
 * <p>이벤트 이름(token·done·error)으로 종류를 구분하고 해당 이벤트에 없는 필드는 직렬화하지
 * 않는다. FastAPI가 done에 함께 주는 usage는 클라이언트 계약에 포함하지 않는다.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MirrorSseEventPayload(
        String delta,
        String content,
        Long messageId,
        String errorCode,
        String errorMessage,
        long createdAt
) {

    public static MirrorSseEventPayload token(String delta, long createdAt) {
        return new MirrorSseEventPayload(delta, null, null, null, null, createdAt);
    }

    public static MirrorSseEventPayload done(String content, long messageId, long createdAt) {
        return new MirrorSseEventPayload(null, content, messageId, null, null, createdAt);
    }

    public static MirrorSseEventPayload error(String errorCode, String errorMessage, long createdAt) {
        return new MirrorSseEventPayload(null, null, null, errorCode, errorMessage, createdAt);
    }
}
