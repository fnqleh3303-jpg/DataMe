package com.b204.datame.profile.share.dto.res;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** 내 공유 링크와 관계 6종의 공개 상태를 함께 반환한다. */
public record ProfileShareSettingsResponse(
        @Schema(description = "프론트엔드 서비스 기준 공유 상대 경로", example = "/u/123")
        String shareUrl,

        List<ProfileShareRelationResponse> relations
) {
}
