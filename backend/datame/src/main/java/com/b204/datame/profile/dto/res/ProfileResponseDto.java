package com.b204.datame.profile.dto.res;

import java.time.LocalDateTime;

public record ProfileResponseDto(
        Long profileId,
        Long relationId,
        String relationType,
        String conversationType,
        String conversationTypeIntro,
        LocalDateTime createdAt
) {
}
