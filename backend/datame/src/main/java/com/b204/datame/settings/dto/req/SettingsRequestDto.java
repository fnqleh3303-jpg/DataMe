package com.b204.datame.settings.dto.req;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public class SettingsRequestDto {
    private Boolean allAlertPermission;
    private Boolean analysisAlert;
    private Boolean chatAlert;
    private Boolean followAlert;
    private Boolean publicRequestAlert;
}
