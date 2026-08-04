package com.b204.datame.notification.dto.res;


import com.b204.datame.notification.domain.NotificationEntity;
import com.b204.datame.notification.domain.NotificationType;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class NotificationResponseDto {
    private Long notificationId;
    private String title;
    private String content;
    private String link;
    private NotificationType type;
    private boolean isRead;
    private LocalDateTime createdAt;

    static public NotificationResponseDto from(NotificationEntity notificationEntity) {
        return NotificationResponseDto.builder()
                .notificationId(notificationEntity.getNotificationId())
                .title(notificationEntity.getTitle())
                .content(notificationEntity.getContent())
                .link(notificationEntity.getLink())
                .type(notificationEntity.getType())
                .isRead(notificationEntity.isRead())
                .createdAt(notificationEntity.getCreatedAt())
                .build();
    }

}
