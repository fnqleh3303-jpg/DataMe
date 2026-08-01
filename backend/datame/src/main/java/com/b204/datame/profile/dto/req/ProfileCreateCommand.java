package com.b204.datame.profile.dto.req;

import java.util.List;

/**
 * 프로필 생성 입력.
 *
 * 분석 결과 콜백 DTO를 profile 패키지가 직접 알지 않게 하는 경계다.
 * 값을 옮겨 담는 책임은 호출하는 analysis 쪽에 있다.
 */
public record ProfileCreateCommand(
        Long userId,
        Long relationId,
        Spectrum spectrum,
        Attachment attachment,
        WordHabit wordHabit,
        List<Word> words
) {

    // 대화 성향. 관계 안정성은 애착 점수에서 계산하므로 여기에 없다.
    public record Spectrum(
            String conversationType,
            String conversationTypeIntro,
            int preferenceEnergy,
            int reaction,
            int replySpeed,
            int participationRate,
            int expression
    ) {
    }

    public record Attachment(
            int avoidantAttachment,
            int anxiousAttachment,
            int secureAttachment
    ) {
    }

    public record WordHabit(
            int questionRate,
            int empathyDayAvg,
            int lmaoRate,
            int lolRate,
            String observation,
            String aiAnalysis
    ) {
    }

    public record Word(String word, int count) {
    }
}
