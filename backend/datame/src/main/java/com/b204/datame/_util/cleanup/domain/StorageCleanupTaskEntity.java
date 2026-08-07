package com.b204.datame._util.cleanup.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "storage_cleanup_task")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StorageCleanupTaskEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "storage_cleanup_task")
    private Long storageCleanupTaskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false, length = 50)
    private StorageCleanupTaskType taskType;

    /**
     * 정리를 요청한 사용자 ID의 스냅샷
     *
     * 회원 삭제 후에도 작업이 남아야 하므로 UserEntity 연관관계나 FK로 매핑하지 않는다.
     * 시스템 정리처럼 사용자와 무관한 작업은 {@code null}일 수 있다.
     */
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "target", nullable = false, length = 1024)
    private String target;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private StorageCleanupTaskEntity(
            Long userId,
            StorageCleanupTaskType taskType,
            String target
    ) {
        if (userId != null && userId <= 0) {
            throw new IllegalArgumentException("userId는 null이거나 양수여야 합니다.");
        }
        if (taskType == null) {
            throw new IllegalArgumentException("taskType은 필수입니다.");
        }
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("target은 필수입니다.");
        }
        this.userId = userId;
        this.taskType = taskType;
        this.target = target.strip();
    }

    public static StorageCleanupTaskEntity create(
            Long userId,
            StorageCleanupTaskType taskType,
            String target
    ) {
        return new StorageCleanupTaskEntity(userId, taskType, target);
    }
}
