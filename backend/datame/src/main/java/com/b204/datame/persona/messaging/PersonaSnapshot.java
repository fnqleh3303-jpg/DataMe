package com.b204.datame.persona.messaging;

import java.util.List;
import java.util.Objects;

/**
 * AI 요청의 {@code persona} 객체다. 질문 접수 시점의 주인 프로필을 복사해 담는다.
 *
 * <p>mirror의 {@code MirrorGenerationProfileSnapshot}과 모양이 비슷하지만 재사용할 수 없다.
 * 계약이 다른 지점이 두 곳이다. 첫째, 점수 묶음의 이름이 {@code scores}가 아니라
 * {@code spectrum}이다. 둘째, {@code wordHabits} 항목이 10자 제한이다. mirror는 30자를 허용하므로
 * 같은 record를 쓰면 11자 이상인 말버릇이 섞여 요청 전체가 거부된다.</p>
 *
 * <p>10자를 넘는 단어는 여기서 예외로 막는다. 걸러내는 일은 스냅샷을 만드는 쪽이 담당한다.
 * 이 record는 계약을 통과하지 못할 값이 조립되는 것을 잡아내는 마지막 방어선이다.</p>
 */
public record PersonaSnapshot(
        String conversationType,
        Spectrum spectrum,
        List<String> wordHabits
) {

    private static final int MAX_CONVERSATION_TYPE_LENGTH = 30;
    private static final int MAX_WORD_HABIT_LENGTH = 10;

    // 계약에는 개수 제한이 없다. 프롬프트 길이를 예측 가능하게 두려고 우리 쪽에서 정한 상한이다.
    private static final int MAX_WORD_HABITS = 10;

    public PersonaSnapshot {
        requireText(conversationType, "conversationType");
        // 이모지처럼 두 칸을 차지하는 문자를 한 글자로 세어 계약의 maxLength와 같은 기준으로 맞춘다.
        if (conversationType.codePointCount(0, conversationType.length()) > MAX_CONVERSATION_TYPE_LENGTH) {
            throw new IllegalArgumentException("conversationType cannot exceed 30 characters.");
        }
        Objects.requireNonNull(spectrum, "spectrum is required.");

        // 빈 배열은 계약상 유효하다. 말버릇이 아직 집계되지 않았다는 뜻이며 요청을 막을 이유가 아니다.
        if (wordHabits == null || wordHabits.size() > MAX_WORD_HABITS) {
            throw new IllegalArgumentException("wordHabits must contain at most 10 items.");
        }
        wordHabits = List.copyOf(wordHabits);
        for (String wordHabit : wordHabits) {
            requireText(wordHabit, "wordHabit");
            if (wordHabit.codePointCount(0, wordHabit.length()) > MAX_WORD_HABIT_LENGTH) {
                throw new IllegalArgumentException("A wordHabit cannot exceed 10 characters.");
            }
        }
    }

    /**
     * 주인의 최신 종합 프로필에 저장된 여섯 가지 성향 점수다.
     *
     * <p>계약의 {@code persona.spectrum}에 그대로 대응한다. 필드 이름과 순서를 바꾸면 AI 쪽
     * 스키마 검증에서 거부되므로 그대로 유지해야 한다.</p>
     */
    public record Spectrum(
            int stableRelationship,
            int preferenceEnergy,
            int reaction,
            int replySpeed,
            int participationRate,
            int expression
    ) {

        public Spectrum {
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
