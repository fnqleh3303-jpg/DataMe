package com.b204.datame.mirror.domain;

import java.util.Arrays;
import java.util.Objects;

/**
 * SSE payload 모델이다. TOKEN, DONE, ERROR는 재생 가능한 Redis Stream 이벤트로 저장한다.
 * HEARTBEAT은 연결마다 전송하는 이벤트이므로 저장하지 않는다.
 */
public record MirrorStreamEvent(
        Type type,
        String delta,
        String content,
        Long messageId,
        String errorCode,
        String errorMessage,
        long createdAt
) {

    public MirrorStreamEvent {
        Objects.requireNonNull(type, "type은 필수입니다.");
        if (createdAt <= 0) {
            throw new IllegalArgumentException("createdAt은 양수여야 합니다.");
        }

        switch (type) {
            case TOKEN -> requireOnlyToken(delta, content, messageId, errorCode, errorMessage);
            case DONE -> requireOnlyDone(delta, content, messageId, errorCode, errorMessage);
            case ERROR -> requireOnlyError(delta, content, messageId, errorCode, errorMessage);
            case HEARTBEAT -> requireNoPayload(delta, content, messageId, errorCode, errorMessage);
        }
    }

    public static MirrorStreamEvent token(String delta, long createdAt) {
        return new MirrorStreamEvent(Type.TOKEN, delta, null, null, null, null, createdAt);
    }

    public static MirrorStreamEvent done(String content, long messageId, long createdAt) {
        return new MirrorStreamEvent(Type.DONE, null, content, messageId, null, null, createdAt);
    }

    public static MirrorStreamEvent error(String errorCode, String errorMessage, long createdAt) {
        return new MirrorStreamEvent(Type.ERROR, null, null, null, errorCode, errorMessage, createdAt);
    }

    public static MirrorStreamEvent heartbeat(long createdAt) {
        return new MirrorStreamEvent(Type.HEARTBEAT, null, null, null, null, null, createdAt);
    }

    private static void requireOnlyToken(
            String delta,
            String content,
            Long messageId,
            String errorCode,
            String errorMessage
    ) {
        requireText(delta, "token.delta");
        requireNull(content, "token.content");
        requireNull(messageId, "token.messageId");
        requireNull(errorCode, "token.errorCode");
        requireNull(errorMessage, "token.errorMessage");
    }

    private static void requireOnlyDone(
            String delta,
            String content,
            Long messageId,
            String errorCode,
            String errorMessage
    ) {
        requireNull(delta, "done.delta");
        requireText(content, "done.content");
        if (messageId == null || messageId <= 0) {
            throw new IllegalArgumentException("done.messageId는 양수여야 합니다.");
        }
        requireNull(errorCode, "done.errorCode");
        requireNull(errorMessage, "done.errorMessage");
    }

    private static void requireOnlyError(
            String delta,
            String content,
            Long messageId,
            String errorCode,
            String errorMessage
    ) {
        requireNull(delta, "error.delta");
        requireNull(content, "error.content");
        requireNull(messageId, "error.messageId");
        requireText(errorCode, "error.errorCode");
        requireText(errorMessage, "error.errorMessage");
    }

    private static void requireNoPayload(
            String delta,
            String content,
            Long messageId,
            String errorCode,
            String errorMessage
    ) {
        requireNull(delta, "heartbeat.delta");
        requireNull(content, "heartbeat.content");
        requireNull(messageId, "heartbeat.messageId");
        requireNull(errorCode, "heartbeat.errorCode");
        requireNull(errorMessage, "heartbeat.errorMessage");
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException(field + "는 필수입니다.");
        }
    }

    private static void requireNull(Object value, String field) {
        if (value != null) {
            throw new IllegalArgumentException(field + "는 포함할 수 없습니다.");
        }
    }

    public enum Type {
        TOKEN("token"),
        DONE("done"),
        ERROR("error"),
        HEARTBEAT("heartbeat");

        private final String wireValue;

        Type(String wireValue) {
            this.wireValue = wireValue;
        }

        public String wireValue() {
            return wireValue;
        }

        public static Type fromWireValue(String value) {
            return Arrays.stream(values())
                    .filter(type -> type.wireValue.equals(value))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("지원하지 않는 스트림 이벤트입니다: " + value));
        }
    }
}
