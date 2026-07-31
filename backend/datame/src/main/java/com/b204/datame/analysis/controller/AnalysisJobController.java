package com.b204.datame.analysis.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.analysis.dto.req.AnalysisJobCreateRequest;
import com.b204.datame.analysis.dto.res.AnalysisJobAcceptedResponse;
import com.b204.datame.analysis.dto.res.AnalysisJobKeyResponse;
import com.b204.datame.analysis.dto.res.AnalysisJobStatusResponse;
import com.b204.datame.analysis.service.AnalysisJobCreateService;
import com.b204.datame.analysis.service.AnalysisJobKeyService;
import com.b204.datame.analysis.service.AnalysisJobQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/analysis-jobs")
@RequiredArgsConstructor
public class AnalysisJobController {

    private final AnalysisJobKeyService analysisJobKeyService;
    private final AnalysisJobCreateService analysisJobCreateService;
    private final AnalysisJobQueryService analysisJobQueryService;

    // 암호화용 RSA 공개키와 jobId 발급
    @GetMapping("/key")
    public ResponseEntity<ApiResponse<AnalysisJobKeyResponse>> getKey(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        AnalysisJobKeyResponse res = analysisJobKeyService.issueKey(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success(res));
    }

    // 암호화된 채팅 원문 제출. 분석은 큐에서 비동기로 처리된다.
    @PostMapping
    public ResponseEntity<ApiResponse<AnalysisJobAcceptedResponse>> createJob(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody AnalysisJobCreateRequest request
    ) {
        AnalysisJobAcceptedResponse res =
                analysisJobCreateService.create(principal.getUserId(), request);
        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(ApiResponse.accepted(res));
    }

    // 분석 상태 조회. 완료 전에 앱을 다시 열었을 때 진행 여부를 확인한다.
    @GetMapping("/{jobId}")
    public ResponseEntity<ApiResponse<AnalysisJobStatusResponse>> getStatus(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long jobId
    ) {
        AnalysisJobStatusResponse res = analysisJobQueryService.findStatus(jobId, principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success(res));
    }
}
