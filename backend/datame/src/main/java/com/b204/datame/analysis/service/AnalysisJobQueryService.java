package com.b204.datame.analysis.service;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.dto.res.AnalysisJobStatusResponse;
import com.b204.datame.analysis.exception.AnalysisErrorCode;
import com.b204.datame.analysis.exception.AnalysisException;
import com.b204.datame.analysis.repository.AnalysisJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AnalysisJobQueryService {

    private final AnalysisJobRepository analysisJobRepository;

    // 분석 상태를 조회한다. 완료 전에 앱을 다시 열었을 때 진행 여부를 확인하는 용도다.
    // 소유권 검증까지 한 쿼리로 끝내 남의 작업과 없는 작업을 모두 404로 통일한다.
    public AnalysisJobStatusResponse findStatus(Long jobId, Long userId) {
        AnalysisJobEntity job = analysisJobRepository
                .findByIdAndUserUserId(jobId, userId)
                .orElseThrow(() -> new AnalysisException(AnalysisErrorCode.JOB_NOT_FOUND));

        return AnalysisJobStatusResponse.from(job);
    }
}
