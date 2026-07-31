package com.b204.datame.analysis.service;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.domain.JobStatus;
import com.b204.datame.analysis.dto.req.AnalysisStatusCallbackRequest;
import com.b204.datame.analysis.event.AnalysisFinishedEvent;
import com.b204.datame.analysis.exception.AnalysisErrorCode;
import com.b204.datame.analysis.exception.AnalysisException;
import com.b204.datame.analysis.repository.AnalysisJobRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisStatusCallbackService {

    private final AnalysisJobRepository analysisJobRepository;
    private final ApplicationEventPublisher eventPublisher;

    // 워커가 알려준 상태를 반영한다.
    // 내부 콜백이라 소유자를 알 수 없으므로 jobId로만 조회한다.
    @Transactional
    public void handle(Long jobId, AnalysisStatusCallbackRequest request) {
        if (!jobId.equals(request.getJobId())) {
            throw new AnalysisException(AnalysisErrorCode.JOB_ID_MISMATCH);
        }

        AnalysisJobEntity job = analysisJobRepository.findById(jobId)
                .orElseThrow(() -> new AnalysisException(AnalysisErrorCode.JOB_NOT_FOUND));

        JobStatus current = job.getStatus();
        JobStatus next = request.getStatus();

        // 사용자가 취소해도 워커는 모르고 계속 돌다가 콜백을 보낸다.
        // 막지 않으면 취소한 작업의 상태가 되살아난다.
        if (current.isTerminal()) {
            log.warn("종료된 작업의 상태 콜백 무시. jobId={}, current={}, next={}", jobId, current, next);
            return;
        }

        if (next == JobStatus.FAILED) {
            job.markFailed(request.getErrorCode());
            eventPublisher.publishEvent(AnalysisFinishedEvent.failed(
                    job.getId(),
                    job.getUserId(),
                    request.getErrorCode(),
                    request.getErrorMessage()
            ));
            return;
        }

        // 재시도나 순서 뒤바뀜으로 이미 지난 상태가 올 수 있다.
        // 상태는 두지 않고 살아 있다는 사실만 기록한다.
        if (!next.isProgressAfter(current)) {
            job.touch();
            return;
        }

        job.applyProgress(next);
    }
}
