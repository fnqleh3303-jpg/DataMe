package com.b204.datame.notification.listener;

import com.b204.datame.notification.domain.NotificationType;
import com.b204.datame.notification.service.NotificationCommandService;
import com.b204.datame.public_request.domain.PublicRequestStatus;
import com.b204.datame.public_request.event.PublicRequestNotificationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PublicRequestNotificationListener {

    private static final String RECEIVED_TITLE = "새로운 공개 대화 요청이 도착했어요";
    private static final String APPROVED_TITLE = "공개 대화 요청이 승인되었어요";
    private static final String REJECTED_TITLE = "공개 대화 요청이 거절되었어요";

    private static final String RECEIVED_CONTENT_FORMAT = "%s님이 대화 공개를 요청했어요.";
    private static final String APPROVED_CONTENT_FORMAT = "%s님이 공개 대화 요청을 승인했어요.";
    private static final String REJECTED_CONTENT_FORMAT = "%s님이 공개 대화 요청을 거절했어요.";
    private static final String ANONYMOUS_RECEIVED_CONTENT = "누군가 대화 공개를 요청했어요.";
    private static final String ANONYMOUS_APPROVED_CONTENT = "누군가 공개 대화 요청을 승인했어요.";
    private static final String ANONYMOUS_REJECTED_CONTENT = "누군가 공개 대화 요청을 거절했어요.";

    private static final String SENT_LINK = "/public-requests/sent";
    private static final String RECEIVED_LINK = "/public-requests/received";

    private final NotificationCommandService notificationCommandService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handlePublicRequest(PublicRequestNotificationEvent event) {
        try {
            notificationCommandService.createIfEnabled(
                    event.recipientUserId(),
                    resolveType(event.status()),
                    resolveTitle(event.status()),
                    resolveContent(event),
                    resolveLink(event.status())
            );
        } catch (RuntimeException exception) {
            log.error(
                    "공개 대화 요청 알림 저장 실패. requestId={}, personaChatId={}, actorUserId={}, recipientUserId={}, status={}",
                    event.requestId(),
                    event.personaChatId(),
                    event.actorUserId(),
                    event.recipientUserId(),
                    event.status(),
                    exception
            );
        }
    }

    private NotificationType resolveType(PublicRequestStatus status) {
        return switch (status) {
            case PENDING -> NotificationType.PUBLIC_REQUEST_PENDING;
            case APPROVED -> NotificationType.PUBLIC_REQUEST_APPROVE;
            case REJECTED -> NotificationType.PUBLIC_REQUEST_REJECT;
        };
    }

    private String resolveTitle(PublicRequestStatus status) {
        return switch (status) {
            case PENDING -> RECEIVED_TITLE;
            case APPROVED -> APPROVED_TITLE;
            case REJECTED -> REJECTED_TITLE;
        };
    }

    private String resolveContent(PublicRequestNotificationEvent event) {
        if (event.anonymousActor()) {
            return switch (event.status()) {
                case PENDING -> ANONYMOUS_RECEIVED_CONTENT;
                case APPROVED -> ANONYMOUS_APPROVED_CONTENT;
                case REJECTED -> ANONYMOUS_REJECTED_CONTENT;
            };
        }

        return switch (event.status()) {
            case PENDING -> RECEIVED_CONTENT_FORMAT.formatted(event.actorName());
            case APPROVED -> APPROVED_CONTENT_FORMAT.formatted(event.actorName());
            case REJECTED -> REJECTED_CONTENT_FORMAT.formatted(event.actorName());
        };
    }

    private String resolveLink(PublicRequestStatus status) {
        return status == PublicRequestStatus.PENDING ? RECEIVED_LINK : SENT_LINK;
    }
}
