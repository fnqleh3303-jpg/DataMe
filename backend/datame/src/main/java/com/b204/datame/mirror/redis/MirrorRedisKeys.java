package com.b204.datame.mirror.redis;

/**
 * 나와의 AI 채팅 Redis 키 이름을 한곳에서 관리한다.
 *
 * <p>채팅 메타데이터는 HASH, 메시지와 SSE 이벤트는 STREAM으로 저장한다.
 * 사용자 채팅 목록은 lastMessageAt을 점수로 사용하는 ZSET이며,
 * 활성 USER 메시지는 갱신 가능한 STRING 임대로 관리한다.</p>
 */
public final class MirrorRedisKeys {

    public static final String CHAT_ID_SEQUENCE = "mirror:id:chat";
    public static final String MESSAGE_ID_SEQUENCE = "mirror:id:message";
    public static final String GENERATION_PENDING_QUEUE = "queue:mirror:pending";
    public static final String GENERATION_PROCESSING_QUEUE = "queue:mirror:processing";

    private MirrorRedisKeys() {
    }

    public static String userChats(long userId) {
        return "mirror:user:" + positiveId(userId, "userId") + ":chats";
    }

    public static String chatMeta(long mirrorChatId) {
        return "mirror:chat:" + positiveId(mirrorChatId, "mirrorChatId") + ":meta";
    }

    public static String chatMessages(long mirrorChatId) {
        return "mirror:chat:" + positiveId(mirrorChatId, "mirrorChatId") + ":messages";
    }

    public static String chatGenerationMessages(long mirrorChatId) {
        return "mirror:chat:" + positiveId(mirrorChatId, "mirrorChatId") + ":generation-messages";
    }

    public static String chatIdempotencyKeys(long mirrorChatId) {
        return "mirror:chat:" + positiveId(mirrorChatId, "mirrorChatId") + ":idempotency-keys";
    }

    public static String activeUserMessage(long mirrorChatId) {
        return "mirror:chat:" + positiveId(mirrorChatId, "mirrorChatId") + ":active-user-message";
    }

    public static String generation(long userMessageId) {
        return "mirror:generation:" + positiveId(userMessageId, "userMessageId");
    }

    public static String generationEvents(long userMessageId) {
        return generation(userMessageId) + ":events";
    }

    public static String idempotency(long userId, String clientMessageId) {
        return "mirror:idempotency:"
                + positiveId(userId, "userId")
                + ":"
                + token(clientMessageId, "clientMessageId");
    }

    public static String cancelledMessage(long userMessageId) {
        return "mirror:cancelled-message:" + positiveId(userMessageId, "userMessageId");
    }

    private static long positiveId(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
        return value;
    }

    private static String token(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "는 필수입니다.");
        }
        if (value.indexOf(':') >= 0) {
            throw new IllegalArgumentException(field + "에는 ':'를 포함할 수 없습니다.");
        }
        return value;
    }
}
