package com.b204.datame.profile.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ConversationStyleMetric {
    STABLE_RELATIONSHIP("관계 안정성", SpectrumSelectionRule.MAX_SCORE),
    PREFERENCE_ENERGY("성향 에너지", SpectrumSelectionRule.THRESHOLD_50),
    REACTION("공감 반응", SpectrumSelectionRule.THRESHOLD_50),
    REPLY_SPEED("답장 속도", SpectrumSelectionRule.THRESHOLD_50),
    PARTICIPATION_RATE("대화 참여도", SpectrumSelectionRule.THRESHOLD_50),
    EXPRESSION("표현 풍부도", SpectrumSelectionRule.THRESHOLD_50);

    private final String label;
    private final SpectrumSelectionRule selectionRule;
}
