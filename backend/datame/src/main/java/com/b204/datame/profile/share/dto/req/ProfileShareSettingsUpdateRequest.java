package com.b204.datame.profile.share.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 내 관계별 공개 설정을 부분 또는 일괄 변경하는 요청이다. */
public record ProfileShareSettingsUpdateRequest(
        @Schema(description = "변경할 관계 목록. 포함되지 않은 관계는 기존 값을 유지합니다.")
        @NotEmpty(message = "변경할 관계를 한 개 이상 입력해야 합니다.")
        @Size(max = 6, message = "관계 설정은 최대 6개까지 변경할 수 있습니다.")
        List<@NotNull(message = "관계 설정 항목은 null일 수 없습니다.") @Valid ProfileShareRelationUpdateRequest> relations
) {
}
