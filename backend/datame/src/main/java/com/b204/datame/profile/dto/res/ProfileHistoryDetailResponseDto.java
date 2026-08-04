package com.b204.datame.profile.dto.res;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** 선택한 스냅샷 시점의 기존 프로필 화면 데이터를 한 번에 반환한다. */
public record ProfileHistoryDetailResponseDto(
        @Schema(description = "사용자가 선택한 프로필 업데이트 기준 ID", example = "152")
        Long snapshotProfileId,

        @Schema(description = "사용자가 선택한 프로필 업데이트 시각", example = "2026-07-20T13:30:00")
        LocalDateTime snapshotAt,

        @Schema(description = "조회한 관계 ID", example = "3")
        Long relationId,

        @Schema(description = "선택 시점에 유효했던 프로필 기본 정보")
        ProfileResponseDto profile,

        @Schema(description = "선택 시점에 유효했던 대화 성향 스펙트럼")
        SpectrumResponseDto spectrum,

        @Schema(description = "선택 시점에 유효했던 말습관 상세")
        WordHabitsResponseDto wordHabits,

        @Schema(description = "동일 시점 종합 프로필과의 비교. 종합 프로필 조회 시 null")
        RelationTraitComparisonResponseDto comparison
) {
}
