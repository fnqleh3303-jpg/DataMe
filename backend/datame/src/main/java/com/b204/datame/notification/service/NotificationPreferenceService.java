package com.b204.datame.notification.service;

import com.b204.datame.notification.domain.NotificationType;
import com.b204.datame.notification.exception.NotificationErrorCode;
import com.b204.datame.notification.exception.NotificationException;
import com.b204.datame.settings.domain.SettingsEntity;
import com.b204.datame.settings.respository.SettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationPreferenceService {

    private final SettingsRepository settingsRepository;

    public boolean isEnabled(Long userId, NotificationType type) {
        SettingsEntity settings = settingsRepository.findByUser_UserId(userId).orElseThrow();

        if (!settings.isAllAlertPermission()) {
            return false;
        }

        return switch (type) {
            case NotificationType.ANALYSIS_COMPLETED, NotificationType.ANALYSIS_FAILED -> settings.isAnalysisAlert();
            case NotificationType.PERSONA_CHAT_STARTED -> settings.isChatAlert();
            case NotificationType.NEW_FOLLOW -> settings.isFollowAlert();
            case NotificationType.PUBLIC_REQUEST_PENDING,
                 NotificationType.PUBLIC_REQUEST_APPROVE,
                 NotificationType.PUBLIC_REQUEST_REJECT -> settings.isPublicRequestAlert();
            default ->
                    throw new NotificationException(NotificationErrorCode.NOT_EXISTS_TYPE);
        };
    }
}
