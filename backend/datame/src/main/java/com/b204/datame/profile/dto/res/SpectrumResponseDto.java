package com.b204.datame.profile.dto.res;

import java.util.List;

public record SpectrumResponseDto(
        Long profileId,
        Long relationId,
        String relationType,
        String conversationType,
        String conversationTypeIntro,
        List<MetricResponse> metrics
) {
    public SpectrumResponseDto {
        metrics = List.copyOf(metrics);
    }

    public record MetricResponse(
            String code,
            String label,
            int score,
            String selectionRule,
            String dominantTag,
            List<TagResponse> tags
    ) {
        public MetricResponse {
            tags = List.copyOf(tags);
        }
    }

    public record TagResponse(
            String code,
            String label,
            int score,
            boolean isDominant,
            String description
    ) {
    }
}
