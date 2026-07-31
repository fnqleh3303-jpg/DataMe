package com.b204.datame.analysis.controller;

import com.b204.datame.analysis.dto.req.AnalysisStatusCallbackRequest;
import com.b204.datame.analysis.service.AnalysisStatusCallbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * FastAPI 워커 전용 콜백.
 *
 * 사용자 JWT가 아니라 X-Internal-Api-Key로 인증한다.
 * 경로가 /internal로 시작해야 InternalApiSecurityConfig의 체인이 잡는다.
 */
@RestController
@RequestMapping("/internal/analysis-jobs")
@RequiredArgsConstructor
public class InternalAnalysisJobController {

    private final AnalysisStatusCallbackService analysisStatusCallbackService;

    // 분석 진행 상태 보고. 본문을 돌려줄 필요가 없어 204로 답한다.
    @PostMapping("/{jobId}/status")
    public ResponseEntity<Void> updateStatus(
            @PathVariable Long jobId,
            @Valid @RequestBody AnalysisStatusCallbackRequest request
    ) {
        analysisStatusCallbackService.handle(jobId, request);
        return ResponseEntity.noContent().build();
    }
}
