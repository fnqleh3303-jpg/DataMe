package com.b204.datame._util.cleanup.repository;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StorageCleanupTaskRepository
        extends JpaRepository<StorageCleanupTaskEntity, Long> {

    List<StorageCleanupTaskEntity> findAllByOrderByCreatedAtAscStorageCleanupTaskIdAsc(
            Pageable pageable
    );

    long deleteByStorageCleanupTaskId(Long storageCleanupTaskId);
}
