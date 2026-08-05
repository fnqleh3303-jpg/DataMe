package com.b204.datame.settings.dto.res;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class SettingsResponseDto {
    private boolean allAlertPermission;
    private boolean analysisAlert;
    private boolean chatAlert;
    private boolean followAlert;
    private boolean publicRequestAlert;
}
