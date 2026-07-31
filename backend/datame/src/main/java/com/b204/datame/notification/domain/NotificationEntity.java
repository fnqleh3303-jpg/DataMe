package com.b204.datame.notification.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 서비스 내 알림.
 *
 * 브랜치 3은 쓰기 경로만 만든다. 조회·읽음 처리 API는 알림 담당자가 붙인다.
 * 그때 스키마를 다시 고치지 않도록 read_at, deleted_at까지 미리 둔다.
 */
@Entity
@Table(
        name = "notification",
        indexes = @Index(
                name = "idx_notification_user_created",
                columnList = "user_id, created_at, notification_id"
        )
)
@Getter
@RequiredArgsConstructor
public class NotificationEntity {

    public NotificationEntity(Long userId, NotificationType type, String title, String content, String link) {
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.content = content;
        this.link = link;
        this.isRead = false;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notification_id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // 값이 늘 때마다 ALTER TABLE을 하지 않도록 native enum 대신 VARCHAR로 만든다.
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, columnDefinition = "VARCHAR(30)")
    private NotificationType type;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "content", length = 500)
    private String content;

    // 알림을 눌렀을 때 이동할 화면 경로.
    @Column(name = "link", length = 255)
    private String link;

    @Column(name = "is_read", nullable = false)
    private boolean isRead;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
