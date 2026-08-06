package com.b204.datame.public_chat.ai;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** BE가 AI에 보내는 공개 대화 제목·요약 생성 요청이다. */
public record PublicChatSummaryRequest(
        long publicRequestId,
        long chatId,
        Relation relation,
        Visitor visitor,
        List<Message> messages
) {
    public static final int MAX_MESSAGES = 200;

    public PublicChatSummaryRequest {
        requirePositive(publicRequestId, "publicRequestId");
        requirePositive(chatId, "chatId");
        Objects.requireNonNull(relation, "relation은 필수입니다.");
        Objects.requireNonNull(visitor, "visitor는 필수입니다.");
        if (messages == null || messages.isEmpty() || messages.size() > MAX_MESSAGES) {
            throw new IllegalArgumentException("messages는 1개 이상 200개 이하여야 합니다.");
        }
        messages = List.copyOf(messages);
    }

    public record Relation(String relationName) {
        public Relation {
            requireText(relationName, 100, "relationName");
        }
    }

    public record Visitor(boolean isAnonymous) {
    }

    public record Message(String role, String content) {
        private static final Set<String> ALLOWED_ROLES = Set.of("user", "ai");

        public Message {
            if (!ALLOWED_ROLES.contains(role)) {
                throw new IllegalArgumentException("role은 user 또는 ai여야 합니다.");
            }
            requireText(content, Integer.MAX_VALUE, "content");
        }
    }

    private static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
    }

    private static void requireText(String value, int maxLength, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "은 필수입니다.");
        }
        if (value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException(field + "은 " + maxLength + "자를 초과할 수 없습니다.");
        }
    }
}
