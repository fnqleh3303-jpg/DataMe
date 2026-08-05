package com.b204.datame.notification.listener;

import com.b204.datame.notification.domain.NotificationType;
import com.b204.datame.notification.service.NotificationCommandService;
import com.b204.datame.persona.event.PersonaChatStartedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PersonaChatStartedNotificationListener {

    private static final String TITLE = "내 AI와 새로운 대화가 시작됐어요";
    private static final String NAMED_CONTENT_FORMAT = "%s님이 내 AI와 새 대화를 시작했어요.";
    private static final String ANONYMOUS_CONTENT = "누군가 내 AI와 새 대화를 시작했어요.";
    private static final String LINK_FORMAT = "/messages?tab=received&chatId=%d";

    private final NotificationCommandService notificationCommandService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handlePersonaChatStarted(PersonaChatStartedEvent event) {
        try {
            notificationCommandService.createIfEnabled(
                    event.ownerUserId(),
                    NotificationType.PERSONA_CHAT_STARTED,
                    TITLE,
                    resolveContent(event),
                    LINK_FORMAT.formatted(event.personaChatId())
            );
        } catch (RuntimeException e) {
            log.error(
                    "내 AI 새 대화 알림 저장 실패. personaChatId={}, ownerUserId={}, visitorUserId={}",
                    event.personaChatId(),
                    event.ownerUserId(),
                    event.visitorUserId(),
                    e
            );
        }
    }

    private String resolveContent(PersonaChatStartedEvent event) {
        if (event.anonymous()) {
            return ANONYMOUS_CONTENT;
        }
        return NAMED_CONTENT_FORMAT.formatted(event.visitorNickname());
    }
}
