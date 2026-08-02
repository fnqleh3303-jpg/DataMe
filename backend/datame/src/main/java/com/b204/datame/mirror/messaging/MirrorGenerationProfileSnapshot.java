package com.b204.datame.mirror.messaging;

import java.util.List;
import java.util.Objects;

/**
 * 비동기 AI 작업 하나에 포함하는 불변 MySQL 프로필 스냅샷이다.
 *
 * <p>FastAPI가 작업을 소비하기 전에 새 프로필이 생성되더라도 큐에 들어간 작업은 동일한 입력을 사용한다.
 * 말투·지식 벡터는 FastAPI가 Qdrant에서 직접 조회하므로 이 스냅샷에 포함하지 않는다.</p>
 */
public record MirrorGenerationProfileSnapshot(
        String conversationType,
        Scores scores,
        List<String> wordHabits
) {

    private static final int MAX_CONVERSATION_TYPE_LENGTH = 30;
    private static final int MAX_WORD_HABITS = 10;
    private static final int MAX_WORD_HABIT_LENGTH = 30;

    public MirrorGenerationProfileSnapshot {
        requireText(conversationType, "conversationType");
        if (conversationType.codePointCount(0, conversationType.length()) > MAX_CONVERSATION_TYPE_LENGTH) {
            throw new IllegalArgumentException("conversationType cannot exceed 30 characters.");
        }
        Objects.requireNonNull(scores, "scores is required.");
        if (wordHabits == null || wordHabits.size() > MAX_WORD_HABITS) {
            throw new IllegalArgumentException("wordHabits must contain at most 10 items.");
        }
        wordHabits = List.copyOf(wordHabits);
        for (String wordHabit : wordHabits) {
            requireText(wordHabit, "wordHabit");
            if (wordHabit.codePointCount(0, wordHabit.length()) > MAX_WORD_HABIT_LENGTH) {
                throw new IllegalArgumentException("A wordHabit cannot exceed 30 characters.");
            }
        }
    }

    /** MySQL 최신 종합 프로필에 저장된 여섯 가지 점수다. */
    public record Scores(
            int stableRelationship,
            int preferenceEnergy,
            int reaction,
            int replySpeed,
            int participationRate,
            int expression
    ) {

        public Scores {
            requireScore(stableRelationship, "stableRelationship");
            requireScore(preferenceEnergy, "preferenceEnergy");
            requireScore(reaction, "reaction");
            requireScore(replySpeed, "replySpeed");
            requireScore(participationRate, "participationRate");
            requireScore(expression, "expression");
        }

        private static void requireScore(int score, String field) {
            if (score < 0 || score > 100) {
                throw new IllegalArgumentException(field + " must be between 0 and 100.");
            }
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
    }
}
