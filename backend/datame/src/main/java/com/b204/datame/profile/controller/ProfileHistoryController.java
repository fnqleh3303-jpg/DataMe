package com.b204.datame.profile.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.profile.dto.res.ProfileHistoryDetailResponseDto;
import com.b204.datame.profile.dto.res.ProfileHistorySliceResponseDto;
import com.b204.datame.profile.service.ProfileHistoryQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/profiles/me/history")
@RequiredArgsConstructor
@Tag(
        name = "프로필 이전 기록",
        description = "로그인 사용자의 프로필 업데이트 목록과 선택한 시점의 관계별 프로필을 조회하는 API"
)
public class ProfileHistoryController {

    private final ProfileHistoryQueryService profileHistoryQueryService;

    /** 최신 업데이트부터 프로필 이력을 Slice 방식으로 조회한다. */
    @Operation(
            summary = "이전 프로필 목록 조회",
            description = "프로필 업데이트 기록을 최신순으로 조회합니다. 응답의 snapshotProfileId는 "
                    + "특정 날짜의 프로필 상태를 다시 조회할 때 사용하는 기준점입니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "조회 성공"
            )
    })
    @GetMapping
    public ResponseEntity<ApiResponse<ProfileHistorySliceResponseDto>> getHistory(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @Parameter(description = "0부터 시작하는 페이지 번호", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "한 페이지에 조회할 기록 수(1~100)", example = "20")
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileHistoryQueryService.getHistory(principal.getUserId(), page, size)
        ));
    }

    /** 선택한 업데이트 시점을 기준으로 요청 관계의 마지막 프로필 상태를 복원한다. */
    @Operation(
            summary = "이전 프로필 상세 조회",
            description = "snapshotProfileId가 가리키는 업데이트 시점에서 선택 관계의 최신 프로필을 조회합니다. "
                    + "관계별 프로필은 같은 시점의 종합 프로필과 비교한 결과도 함께 반환합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "조회 성공"
            )
    })
    @GetMapping("/{snapshotProfileId}/relations/{relationId}")
    public ResponseEntity<ApiResponse<ProfileHistoryDetailResponseDto>> getHistoryDetail(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @Parameter(
                    description = "목록 조회에서 받은 프로필 업데이트 기준 ID",
                    example = "152"
            )
            @PathVariable Long snapshotProfileId,

            @Parameter(description = "조회할 관계 ID", example = "1")
            @PathVariable Long relationId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileHistoryQueryService.getHistoryDetail(
                        principal.getUserId(),
                        snapshotProfileId,
                        relationId
                )
        ));
    }
}
