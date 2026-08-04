package com.b204.datame.profile.share.dto.res;

import io.swagger.v3.oas.annotations.media.Schema;

/** 공유 설정 화면에 표시할 관계 한 건의 현재 상태다. */
public record ProfileShareRelationResponse(
        @Schema(example = "1")
        Long relationId,

        @Schema(example = "overall")
        String relationType,

        @Schema(description = "현재 방문자에게 공개되는지 여부", example = "true")
        boolean isPublic,

        @Schema(description = "해당 관계의 분석 프로필 존재 여부", example = "true")
        boolean hasProfile
) {
}
