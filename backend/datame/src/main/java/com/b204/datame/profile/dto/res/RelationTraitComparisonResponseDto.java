package com.b204.datame.profile.dto.res;

import java.util.List;

/**
 * 최신 종합 프로필과 선택 관계 프로필의 대화 성향 차이를 화면에 전달합니다.
 * 원점수와 규칙 기반 문장을 함께 내려 프런트가 비교 정책을 다시 계산하지 않게 합니다.
 */
public record RelationTraitComparisonResponseDto(
        Long overallProfileId,
        Long relationProfileId,
        Long relationId,
        String relationType,
        String conversationType,
        String conversationTypeIntro,
        List<MetricComparisonResponse> metrics
) {
    public RelationTraitComparisonResponseDto {
        metrics = List.copyOf(metrics);
    }

    public record MetricComparisonResponse(
            String code,
            String label,
            int overallScore,
            int relationScore,
            int difference,
            ComparisonLevel comparisonLevel,
            // 관계 안정성 축에서만 대표 애착 유형을 제공하며, 나머지 축은 null입니다.
            String representativeTag,
            String insight
    ) {
    }

    /**
     * relationScore - overallScore의 방향과 크기를 나타냅니다.
     * 높고 낮음은 성향의 우열이 아니라 DB 원점수의 증감 방향입니다.
     */
    public enum ComparisonLevel {
        RELATION_SCORE_LOWER,
        RELATION_SCORE_SLIGHTLY_LOWER,
        SIMILAR,
        RELATION_SCORE_SLIGHTLY_HIGHER,
        RELATION_SCORE_HIGHER
    }
}
