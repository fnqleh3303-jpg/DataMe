package com.b204.datame.notification.service;

import com.b204.datame.notification.domain.NotificationType;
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
            case ANALYSIS_COMPLETED, ANALYSIS_FAILED -> settings.isAnalysisAlert();
            case PERSONA_CHAT_STARTED -> settings.isChatAlert();
            case NEW_FOLLOW -> settings.isFollowAlert();
        };
    }
}
