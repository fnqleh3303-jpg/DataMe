package com.b204.datame.profile.dto.res;

import java.time.LocalDateTime;

public record ProfileResponseDto(
        Long profileId,
        String relationType,
        String aiSummary,
        LocalDateTime createdAt
) {
}
