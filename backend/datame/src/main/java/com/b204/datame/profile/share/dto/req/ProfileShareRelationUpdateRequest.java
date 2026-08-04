package com.b204.datame.profile.share.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** 관계 한 건의 공개 상태 변경 요청이다. */
public record ProfileShareRelationUpdateRequest(
        @Schema(description = "관계 ID", example = "1")
        @NotNull(message = "relationId는 필수 입력 값입니다.")
        Long relationId,

        @Schema(description = "공개 여부", example = "true")
        @NotNull(message = "isPublic은 필수 입력 값입니다.")
        Boolean isPublic
) {
}
