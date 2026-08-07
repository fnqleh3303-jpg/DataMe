package com.b204.datame.analysis.scheduler;

import com.b204.datame.analysis.service.AnalysisJobCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AnalysisJobCleanupScheduler {

    private final AnalysisJobCleanupService cleanupService;

    @Scheduled(fixedDelayString = "${datame.analysis.cleanup.fixed-delay}")
    public void cleanup() {
        try {
            int deletedCount = cleanupService.cleanupBatch();
            if (deletedCount > 0) {
                log.info("종료된 분석 작업을 삭제했습니다. deletedCount={}", deletedCount);
            }
        } catch (RuntimeException exception) {
            log.error("종료된 분석 작업 삭제에 실패했습니다. 다음 실행에서 재시도합니다.", exception);
        }
    }
}
