package com.b204.datame.mirror.messaging;

import java.util.List;
import java.util.Objects;

/**
 * USER 메시지 하나를 Spring에서 FastAPI로 전달하는 Redis 큐 계약이다.
 *
 * <p>USER 메시지 ID를 저장 메시지 ID와 비동기 작업 ID로 함께 사용하므로 별도 생성 ID를 만들지 않는다.
 * Spring은 불변 MySQL 프로필 스냅샷과 Redis 이전 메시지 최대 10개를 포함한다.
 * FastAPI는 말투·지식 벡터를 Qdrant에서 직접 조회한다.</p>
 */
public record MirrorGenerationQueueMessage(
        long userMessageId,
        long chatId,
        long userId,
        String question,
        MirrorGenerationProfileSnapshot profile,
        List<MirrorGenerationHistoryMessage> history
) {

    private static final int MAX_HISTORY_SIZE = 10;
    private static final int MAX_QUESTION_LENGTH = 2_000;

    public MirrorGenerationQueueMessage {
        requirePositive(userMessageId, "userMessageId");
        requirePositive(chatId, "chatId");
        requirePositive(userId, "userId");
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question is required.");
        }
        if (question.codePointCount(0, question.length()) > MAX_QUESTION_LENGTH) {
            throw new IllegalArgumentException("question cannot exceed 2000 characters.");
        }
        Objects.requireNonNull(profile, "profile is required.");
        if (history == null || history.size() > MAX_HISTORY_SIZE) {
            throw new IllegalArgumentException("history must contain at most 10 items.");
        }
        history = List.copyOf(history);
    }

    private static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be positive.");
        }
    }
}
