package com.b204.datame._util.cleanup.scheduler;

import com.b204.datame._util.cleanup.service.StorageCleanupTaskProcessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class StorageCleanupScheduler {

    private final StorageCleanupTaskProcessor processor;
    private final int batchSize;

    public StorageCleanupScheduler(
            StorageCleanupTaskProcessor processor,
            @Value("${datame.cleanup.scheduler.batch-size}") int batchSize
    ) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("cleanup scheduler batchSize는 양수여야 합니다.");
        }
        this.processor = processor;
        this.batchSize = batchSize;
    }

    /** 이전 실행이 끝난 뒤 설정된 시간(기본 10)이 지나면 다음 cleanup batch를 실행한다. */
    @Scheduled(fixedDelayString = "${datame.cleanup.scheduler.fixed-delay}")
    public void cleanup() {
        int completedCount = processor.processBatch(batchSize);
        if (completedCount > 0) {
            log.info("Storage cleanup 작업을 완료했습니다. completedCount={}", completedCount);
        }
    }
}
