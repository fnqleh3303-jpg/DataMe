package com.b204.datame.settings.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.settings.dto.req.SettingsRequestDto;
import com.b204.datame.settings.dto.res.SettingsResponseDto;
import com.b204.datame.settings.service.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/settings")
@RequiredArgsConstructor
public class SettingsController {
    private final SettingsService settingsService;

    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<SettingsResponseDto>> getUserSetting(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        SettingsResponseDto settingsResponseDto = settingsService.getUserSetting(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success(settingsResponseDto));
    }
    @PatchMapping("/notifications")
    public ResponseEntity<ApiResponse<SettingsResponseDto>> patchUserSetting(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @RequestBody SettingsRequestDto settingsRequestDto
            ) {
        SettingsResponseDto settingsResponseDto = settingsService.setUserSetting(principal.getUserId(), settingsRequestDto);
        return ResponseEntity.ok(ApiResponse.success(settingsResponseDto));
    }
}
