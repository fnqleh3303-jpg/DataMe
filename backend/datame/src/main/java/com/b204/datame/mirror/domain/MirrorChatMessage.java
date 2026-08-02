package com.b204.datame.mirror.domain;

import java.util.Objects;

/**
 * Redis Stream 레코드 하나로 저장하는 채팅 메시지다.
 *
 * <p>USER 메시지 ID가 AI 생성 작업도 식별하므로 USER/AI 메시지에 별도 생성 ID를 저장하지 않는다.</p>
 */
public record MirrorChatMessage(
        long messageId,
        long mirrorChatId,
        MirrorMessageRole role,
        String content,
        long createdAt
) {

    public MirrorChatMessage {
        requirePositive(messageId, "messageId");
        requirePositive(mirrorChatId, "mirrorChatId");
        Objects.requireNonNull(role, "role은 필수입니다.");

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("content는 필수입니다.");
        }
        requirePositive(createdAt, "createdAt");
    }

    private static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
    }
}
