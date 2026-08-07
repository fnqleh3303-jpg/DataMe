package com.b204.datame._util.cleanup.handler;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;
import com.b204.datame._util.storage.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class S3ObjectCleanupHandler implements StorageCleanupHandler {

    private final StorageService storageService;

    @Override
    public StorageCleanupTaskType supports() {
        return StorageCleanupTaskType.S3_OBJECT;
    }

    @Override
    public void cleanup(StorageCleanupTaskEntity task) {
        storageService.delete(task.getTarget());
    }
}
