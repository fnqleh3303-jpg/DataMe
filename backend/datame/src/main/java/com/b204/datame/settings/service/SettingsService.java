package com.b204.datame.settings.service;

import com.b204.datame.settings.domain.SettingsEntity;
import com.b204.datame.settings.dto.req.SettingsRequestDto;
import com.b204.datame.settings.dto.res.SettingsResponseDto;
import com.b204.datame.settings.respository.SettingsRepository;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SettingsService {
    private final SettingsRepository settingsRepository;

    @Transactional(readOnly = true)
    public SettingsResponseDto getUserSetting(Long userId) {
        SettingsEntity settingsEntity = settingsRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_EMAIL));


        return SettingsResponseDto.builder()
                .allAlertPermission(settingsEntity.isAllAlertPermission())
                .analysisAlert(settingsEntity.isAnalysisAlert())
                .chatAlert(settingsEntity.isChatAlert())
                .followAlert(settingsEntity.isFollowAlert())
                .publicRequestAlert(settingsEntity.isPublicRequestAlert())
                .build();
    }
    @Transactional
    public SettingsResponseDto setUserSetting(Long userId, SettingsRequestDto settingsRequestDto) {

        SettingsEntity settingsEntity = settingsRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_EMAIL));

        settingsEntity.setBySettingRequestDto(settingsRequestDto);

        return SettingsResponseDto.builder()
                .allAlertPermission(settingsEntity.isAllAlertPermission())
                .analysisAlert(settingsEntity.isAnalysisAlert())
                .chatAlert(settingsEntity.isChatAlert())
                .followAlert(settingsEntity.isFollowAlert())
                .publicRequestAlert(settingsEntity.isPublicRequestAlert())
                .build();
    }
}
