package com.b204.datame.analysis.service;

import com.b204.datame.analysis.domain.JobStatus;
import com.b204.datame.analysis.repository.AnalysisJobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AnalysisJobCleanupService {

    private final AnalysisJobRepository analysisJobRepository;
    private final Duration completedRetention;
    private final Duration failedRetention;
    private final int batchSize;

    public AnalysisJobCleanupService(
            AnalysisJobRepository analysisJobRepository,
            @Value("${datame.analysis.cleanup.completed-retention}") Duration completedRetention,
            @Value("${datame.analysis.cleanup.failed-retention}") Duration failedRetention,
            @Value("${datame.analysis.cleanup.batch-size}") int batchSize
    ) {
        if (completedRetention.isNegative() || failedRetention.isNegative()) {
            throw new IllegalArgumentException("분석 작업 보존 기간은 음수일 수 없습니다.");
        }
        if (batchSize <= 0) {
            throw new IllegalArgumentException("분석 작업 cleanup batchSize는 양수여야 합니다.");
        }
        this.analysisJobRepository = analysisJobRepository;
        this.completedRetention = completedRetention;
        this.failedRetention = failedRetention;
        this.batchSize = batchSize;
    }

    @Transactional
    public int cleanupBatch() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime completedCutoff = now.minus(completedRetention);
        LocalDateTime failedCutoff = now.minus(failedRetention);

        List<Long> targetIds = analysisJobRepository.findCleanupTargetIds(
                JobStatus.COMPLETED,
                completedCutoff,
                JobStatus.FAILED,
                failedCutoff,
                PageRequest.of(0, batchSize)
        );
        if (targetIds.isEmpty()) {
            return 0;
        }

        return analysisJobRepository.deleteCleanupTargets(
                targetIds,
                JobStatus.COMPLETED,
                completedCutoff,
                JobStatus.FAILED,
                failedCutoff
        );
    }
}
