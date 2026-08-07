package com.b204.datame._util.cleanup.service;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;
import com.b204.datame._util.cleanup.repository.StorageCleanupTaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StorageCleanupTaskService {

    private final StorageCleanupTaskRepository storageCleanupTaskRepository;

    @Transactional
    public StorageCleanupTaskEntity enqueue(StorageCleanupTaskType taskType, String target) {
        return enqueue(null, taskType, target);
    }

    @Transactional
    public StorageCleanupTaskEntity enqueue(
            Long userId,
            StorageCleanupTaskType taskType,
            String target
    ) {
        return storageCleanupTaskRepository.save(
                StorageCleanupTaskEntity.create(userId, taskType, target)
        );
    }

    @Transactional(readOnly = true)
    public List<StorageCleanupTaskEntity> findOldestTasks(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit은 양수여야 합니다.");
        }

        return storageCleanupTaskRepository
                .findAllByOrderByCreatedAtAscStorageCleanupTaskIdAsc(
                        PageRequest.of(0, limit)
                );
    }

    /**
     * 정리가 끝난 작업을 제거한다.
     *
     * @return 삭제된 작업이 있으면 {@code true}, 이미 삭제된 작업이면 {@code false}
     */
    @Transactional
    public boolean complete(Long storageCleanupTaskId) {
        if (storageCleanupTaskId == null || storageCleanupTaskId <= 0) {
            throw new IllegalArgumentException("storageCleanupTaskId는 양수여야 합니다.");
        }

        return storageCleanupTaskRepository
                .deleteByStorageCleanupTaskId(storageCleanupTaskId) > 0;
    }
}
