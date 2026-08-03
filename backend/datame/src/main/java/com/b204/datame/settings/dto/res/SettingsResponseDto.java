package com.b204.datame.settings.dto.res;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
public class SettingsResponseDto {
    private boolean allAlertPermission;
    private boolean analysisAlert;
    private boolean chatAlert;
    private boolean profileVisitAlert;
}
