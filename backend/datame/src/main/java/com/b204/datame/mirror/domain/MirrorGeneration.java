package com.b204.datame.mirror.domain;

import java.util.Objects;

/**
 * Redis에서 userMessageId를 키로 관리하는 AI 생성 작업 상태다.
 * 활성 임대가 끝난 뒤에도 재시도와 SSE 재연결을 위해 상태 HASH를 일정 기간 보존한다.
 */
public record MirrorGeneration(
        long mirrorChatId,
        long userId,
        long userMessageId,
        MirrorGenerationStatus status,
        int attempt,
        long createdAt,
        long updatedAt
) {

    public MirrorGeneration {
        requirePositive(mirrorChatId, "mirrorChatId");
        requirePositive(userId, "userId");
        requirePositive(userMessageId, "userMessageId");
        Objects.requireNonNull(status, "status는 필수입니다.");

        if (attempt < 0) {
            throw new IllegalArgumentException("attempt는 0 이상이어야 합니다.");
        }
        requirePositive(createdAt, "createdAt");
        if (updatedAt < createdAt) {
            throw new IllegalArgumentException("updatedAt은 createdAt보다 빠를 수 없습니다.");
        }
    }

    private static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
    }

}
