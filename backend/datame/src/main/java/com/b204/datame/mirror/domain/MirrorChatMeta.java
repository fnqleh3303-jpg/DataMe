package com.b204.datame.mirror.domain;

/**
 * Redis HASH에 저장하는 최소 채팅 메타데이터다.
 *
 * <p>lastMessageAt은 사용자 채팅 ZSET 점수가 관리하므로 중복 저장하지 않는다.
 * 제목은 최초 USER 메시지에서 한 번만 만든다.</p>
 */
public record MirrorChatMeta(
        long mirrorChatId,
        long userId,
        String title,
        long createdAt,
        long lastViewedAt
) {

    private static final int TITLE_MAX_LENGTH = 30;

    public MirrorChatMeta {
        requirePositive(mirrorChatId, "mirrorChatId");
        requirePositive(userId, "userId");
        requireText(title, TITLE_MAX_LENGTH, "title");
        requirePositive(createdAt, "createdAt");
        requireNotBefore(lastViewedAt, createdAt, "lastViewedAt");
    }

    public static MirrorChatMeta fromFirstMessage(
            long mirrorChatId,
            long userId,
            String firstMessage,
            long createdAt
    ) {
        return new MirrorChatMeta(
                mirrorChatId,
                userId,
                truncateTitle(firstMessage),
                createdAt,
                createdAt
        );
    }

    private static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
    }

    private static void requireNotBefore(long value, long lowerBound, String field) {
        if (value < lowerBound) {
            throw new IllegalArgumentException(field + "는 createdAt보다 빠를 수 없습니다.");
        }
    }

    private static void requireText(String value, int maxLength, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "는 필수입니다.");
        }
        if (value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException(field + "는 " + maxLength + "자를 넘을 수 없습니다.");
        }
    }

    private static String truncateTitle(String firstMessage) {
        if (firstMessage == null || firstMessage.isBlank()) {
            throw new IllegalArgumentException("firstMessage는 필수입니다.");
        }

        String normalized = firstMessage.strip();
        int codePointCount = normalized.codePointCount(0, normalized.length());
        int titleLength = Math.min(codePointCount, TITLE_MAX_LENGTH);
        int endIndex = normalized.offsetByCodePoints(0, titleLength);
        return normalized.substring(0, endIndex);
    }
}
