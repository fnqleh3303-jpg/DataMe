package com.b204.datame.profile.dto.res;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

/** Spring Slice 내부 구조를 API에 노출하지 않는 프로필 이력 목록 응답이다. */
public record ProfileHistorySliceResponseDto(
        @Schema(description = "최신 업데이트부터 정렬된 프로필 이력")
        List<HistoryItem> items,

        @Schema(description = "0부터 시작하는 현재 페이지 번호", example = "0")
        int page,

        @Schema(description = "요청한 페이지 크기", example = "20")
        int size,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        boolean hasNext
) {
    public ProfileHistorySliceResponseDto {
        items = List.copyOf(items);
    }

    /** 하나의 프로필 업데이트 행이며, snapshotProfileId는 이후 상세 조회의 기준점으로 사용한다. */
    public record HistoryItem(
            @Schema(description = "상세 조회의 시간 기준점으로 사용할 프로필 ID", example = "152")
            Long snapshotProfileId,

            @Schema(description = "해당 업데이트가 생성된 시각", example = "2026-07-20T13:30:00")
            LocalDateTime snapshotAt,

            @Schema(description = "이 기록에서 실제로 업데이트된 관계 ID", example = "3")
            Long updatedRelationId,

            @Schema(description = "업데이트된 관계 유형", example = "friend")
            String relationType,

            @Schema(description = "업데이트된 프로필의 대화 유형", example = "조용한 분위기 메이커")
            String conversationType
    ) {
    }
}
