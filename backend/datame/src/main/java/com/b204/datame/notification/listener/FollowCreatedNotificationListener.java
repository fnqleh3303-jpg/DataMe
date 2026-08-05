package com.b204.datame.notification.listener;

import com.b204.datame.notification.domain.NotificationType;
import com.b204.datame.notification.service.NotificationCommandService;
import com.b204.datame.user.account.event.FollowCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class FollowCreatedNotificationListener {

    private static final String TITLE = "새로운 팔로워가 생겼어요";
    private static final String CONTENT_FORMAT = "%s님이 회원님을 팔로우하기 시작했어요.";
    private static final String LINK_FORMAT = "/friends/%d";

    private final NotificationCommandService notificationCommandService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleFollowCreated(FollowCreatedEvent event) {
        try {
            notificationCommandService.createIfEnabled(
                    event.targetUserId(),
                    NotificationType.NEW_FOLLOW,
                    TITLE,
                    CONTENT_FORMAT.formatted(event.followerNickname()),
                    LINK_FORMAT.formatted(event.followerUserId())
            );
        } catch (RuntimeException e) {
            log.error(
                    "새 팔로우 알림 저장 실패. followId={}, followerUserId={}, targetUserId={}",
                    event.followId(),
                    event.followerUserId(),
                    event.targetUserId(),
                    e
            );
        }
    }
}
