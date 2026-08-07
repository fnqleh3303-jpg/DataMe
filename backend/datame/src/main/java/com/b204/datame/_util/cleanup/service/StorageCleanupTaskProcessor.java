package com.b204.datame._util.cleanup.service;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;
import com.b204.datame._util.cleanup.handler.StorageCleanupHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class StorageCleanupTaskProcessor {

    private final StorageCleanupTaskService taskService;
    private final Map<StorageCleanupTaskType, StorageCleanupHandler> handlers;

    public StorageCleanupTaskProcessor(
            StorageCleanupTaskService taskService,
            List<StorageCleanupHandler> handlers
    ) {
        this.taskService = taskService;
        this.handlers = buildHandlerMap(handlers);
    }

    /**
     * 오래된 작업부터 처리한다. 실패한 작업은 테이블에 남겨 다음 실행에서 재시도한다.
     *
     * @return 이번 실행에서 정리와 작업 삭제까지 완료한 작업 수
     *
     * 나중에 Spring Batch로도 고도화할 수 있을 듯 하다.
     */
    public int processBatch(int limit) {
        int completedCount = 0;
        for (StorageCleanupTaskEntity task : taskService.findOldestTasks(limit)) {
            if (process(task)) {
                completedCount++;
            }
        }
        return completedCount;
    }

    private boolean process(StorageCleanupTaskEntity task) {
        StorageCleanupHandler handler = handlers.get(task.getTaskType());
        if (handler == null) {
            log.error(
                    "Storage cleanup handler가 없습니다. taskId={}, taskType={}",
                    task.getStorageCleanupTaskId(),
                    task.getTaskType()
            );
            return false;
        }

        try {
            handler.cleanup(task);
            taskService.complete(task.getStorageCleanupTaskId());
            return true;
        } catch (RuntimeException exception) {
            log.error(
                    "Storage cleanup 작업에 실패했습니다. taskId={}, taskType={}, userId={}, target={}",
                    task.getStorageCleanupTaskId(),
                    task.getTaskType(),
                    task.getUserId(),
                    task.getTarget(),
                    exception
            );
            return false;
        }
    }

    private Map<StorageCleanupTaskType, StorageCleanupHandler> buildHandlerMap(
            List<StorageCleanupHandler> handlerList
    ) {
        Map<StorageCleanupTaskType, StorageCleanupHandler> result =
                new EnumMap<>(StorageCleanupTaskType.class);

        for (StorageCleanupHandler handler : handlerList) {
            StorageCleanupHandler previous = result.put(handler.supports(), handler);
            if (previous != null) {
                throw new IllegalStateException(
                        "중복된 StorageCleanupHandler가 있습니다: " + handler.supports()
                );
            }
        }
        return Map.copyOf(result);
    }
}
