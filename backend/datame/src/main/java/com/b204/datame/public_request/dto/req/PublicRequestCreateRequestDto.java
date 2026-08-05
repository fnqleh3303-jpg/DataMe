package com.b204.datame.public_request.dto.req;

import com.b204.datame.public_request.domain.PublicRequestScopeType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PublicRequestCreateRequestDto(
        @NotNull(message = "approverId는 필수입니다.")
        @Positive(message = "approverId는 양수여야 합니다.")
        Long approverId,

        @NotNull(message = "scopeType은 필수입니다.")
        PublicRequestScopeType scopeType,

        @NotNull(message = "isAnonymous는 필수입니다.")
        Boolean isAnonymous,

        @NotNull(message = "startMessageId는 필수입니다.")
        @Positive(message = "startMessageId는 양수여야 합니다.")
        Long startMessageId,

        @NotNull(message = "endMessageId는 필수입니다.")
        @Positive(message = "endMessageId는 양수여야 합니다.")
        Long endMessageId
) {
}
