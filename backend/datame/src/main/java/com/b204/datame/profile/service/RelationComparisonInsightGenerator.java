package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.ConversationStyleMetric;
import com.b204.datame.profile.dto.res.RelationTraitComparisonResponseDto.ComparisonLevel;

/**
 * AI 호출 없이 종합 대비 관계 프로필의 점수 차이를 사용자 문장으로 변환합니다.
 */
final class RelationComparisonInsightGenerator {

    // 10점부터 차이를 표현하고, 20점부터 강조 강도를 한 단계 높이는 제품 정책입니다.
    static final int NOTICEABLE_DIFFERENCE = 10;
    static final int CLEAR_DIFFERENCE = 20;

    private RelationComparisonInsightGenerator() {
    }

    static ComparisonLevel classify(int difference) {
        if (difference >= CLEAR_DIFFERENCE) {
            return ComparisonLevel.RELATION_SCORE_HIGHER;
        }
        if (difference >= NOTICEABLE_DIFFERENCE) {
            return ComparisonLevel.RELATION_SCORE_SLIGHTLY_HIGHER;
        }
        if (difference <= -CLEAR_DIFFERENCE) {
            return ComparisonLevel.RELATION_SCORE_LOWER;
        }
        if (difference <= -NOTICEABLE_DIFFERENCE) {
            return ComparisonLevel.RELATION_SCORE_SLIGHTLY_LOWER;
        }
        return ComparisonLevel.SIMILAR;
    }

    static String generate(
            ConversationStyleMetric metric,
            String relationType,
            ComparisonLevel level,
            String representativeTag
    ) {
        String subject = subject(relationType);

        if (metric == ConversationStyleMetric.STABLE_RELATIONSHIP) {
            return attachmentInsight(subject, level, representativeTag);
        }
        if (level == ComparisonLevel.SIMILAR) {
            return subject + " " + metric.getLabel() + "는 종합과 비슷한 편이에요.";
        }

        boolean primaryDirection = level == ComparisonLevel.RELATION_SCORE_SLIGHTLY_HIGHER
                || level == ComparisonLevel.RELATION_SCORE_HIGHER;
        String degree = level == ComparisonLevel.RELATION_SCORE_HIGHER
                || level == ComparisonLevel.RELATION_SCORE_LOWER
                ? "더 "
                : "조금 더 ";

        return subject + " 종합보다 " + metricInsight(metric, primaryDirection, degree);
    }

    private static String attachmentInsight(
            String subject,
            ComparisonLevel level,
            String representativeTag
    ) {
        if (representativeTag == null || representativeTag.isBlank()) {
            throw new IllegalArgumentException("representativeTag must not be blank");
        }
        if (level == ComparisonLevel.SIMILAR) {
            return subject + " 관계 안정감은 종합과 비슷하며, "
                    + representativeTag + " 모습이 드러나요.";
        }

        boolean higher = level == ComparisonLevel.RELATION_SCORE_SLIGHTLY_HIGHER
                || level == ComparisonLevel.RELATION_SCORE_HIGHER;
        String degree = level == ComparisonLevel.RELATION_SCORE_HIGHER
                || level == ComparisonLevel.RELATION_SCORE_LOWER
                ? "더 "
                : "조금 더 ";
        String direction = higher ? "높은" : "낮은";

        return subject + " 종합보다 관계 안정감이 " + degree + direction
                + " 편이며, " + representativeTag + " 모습이 드러나요.";
    }

    private static String metricInsight(
            ConversationStyleMetric metric,
            boolean primaryDirection,
            String degree
    ) {
        return switch (metric) {
            // 각 DB 원점수는 첫 번째(primary) 유형의 비율이며 낮아질수록 반대 유형에 가까워집니다.
            case PREFERENCE_ENERGY -> primaryDirection
                    ? "감정과 분위기를 " + degree + "섬세하게 살피는 편이에요."
                    : degree + "주도적이고 솔직하게 대화하는 편이에요.";
            case REACTION -> primaryDirection
                    ? "상대의 감정에 " + degree + "공감하며 반응하는 편이에요."
                    : "사실과 해결 방법에 " + degree + "집중해 반응하는 편이에요.";
            case REPLY_SPEED -> primaryDirection
                    ? degree + "빠르게 답장하는 편이에요."
                    : degree + "여유 있게 답장하는 편이에요.";
            case PARTICIPATION_RATE -> primaryDirection
                    ? "질문과 화제를 " + degree + "자주 꺼내는 편이에요."
                    : "상대의 이야기를 " + degree + "많이 듣는 편이에요.";
            case EXPRESSION -> primaryDirection
                    ? "사진, 영상, 이모티콘 등을 " + degree + "많이 사용하는 편이에요."
                    : "텍스트 중심으로 " + degree + "간결하게 표현하는 편이에요.";
            case STABLE_RELATIONSHIP -> throw new IllegalArgumentException(
                    "관계 안정성은 애착 유형 전용 문장으로 생성해야 합니다."
            );
        };
    }

    private static String subject(String relationType) {
        return switch (relationType) {
            case "friend" -> "친구일 때";
            case "romantic" -> "연인일 때";
            case "family" -> "가족과 대화할 때";
            case "colleague" -> "동료와 대화할 때";
            case "other" -> "기타 관계에서 대화할 때";
            // 기타와 잘못된 관계 코드를 구분해 데이터 계약 위반을 조기에 발견합니다.
            default -> throw new IllegalArgumentException("Unsupported relationType: " + relationType);
        };
    }
}
