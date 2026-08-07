package com.b204.datame._util.cleanup.handler;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;

/** 저장소 종류별 정리 작업을 실행한다. 구현은 같은 작업이 반복 실행되어도 안전해야 한다. */
public interface StorageCleanupHandler {

    StorageCleanupTaskType supports();

    void cleanup(StorageCleanupTaskEntity task);
}
