package com.b204.datame.profile.dto.res;

import java.util.List;

public record WordHabitsResponseDto(
        Long profileId,
        Long relationId,
        String relationType,
        WordAnalysisResponse wordAnalysis,
        List<WordCountResponse> wordCount
) {
    public WordHabitsResponseDto {
        wordCount = List.copyOf(wordCount);
    }

    public record WordAnalysisResponse(
            int questionRate,
            int empathyDayAvg,
            int lmaoRate,
            int lolRate,
            String observation,
            String aiAnalysis
    ) {
    }

    public record WordCountResponse(
            String word,
            int count
    ) {
    }
}
