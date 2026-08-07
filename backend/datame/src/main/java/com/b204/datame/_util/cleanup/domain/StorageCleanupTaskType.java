package com.b204.datame._util.cleanup.domain;

/**
 * 외부 저장소에서 수행할 정리 작업의 종류다.
 *
 * <p>새 저장소 정리 작업을 추가할 때는 문자열로 저장되는 enum 값만 확장하면 된다.</p>
 */
public enum StorageCleanupTaskType {
    S3_OBJECT,
    MIRROR_CHAT,
    PERSONA_CHAT,
    ACCESS_TOKEN_REVOCATION,
    REFRESH_TOKEN_REVOCATION
}
