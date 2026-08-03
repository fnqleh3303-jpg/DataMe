package com.b204.datame.notification.service;

import com.b204.datame.notification.domain.NotificationEntity;
import com.b204.datame.notification.domain.NotificationType;
import com.b204.datame.notification.repository.NotificationRepository;
import com.b204.datame.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationCommandService {

    private static final int MAX_CONTENT_LENGTH = 500;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    // 알림을 저장한다.
    // AFTER_COMMIT 리스너는 이미 트랜잭션이 끝난 뒤라 새 트랜잭션이 없으면 insert가 조용히 사라진다.
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void create(Long userId, NotificationType type, String title, String content, String link) {
        notificationRepository.save(
                new NotificationEntity(
                        userRepository.getReferenceById(userId),
                        type,
                        title,
                        truncate(content),
                        link
                )
        );
    }

    // 본문은 워커가 보낸 오류 메시지가 그대로 들어올 수 있어 길이를 보장할 수 없다.
    private String truncate(String content) {
        if (content == null || content.length() <= MAX_CONTENT_LENGTH) {
            return content;
        }
        return content.substring(0, MAX_CONTENT_LENGTH);
    }
}
