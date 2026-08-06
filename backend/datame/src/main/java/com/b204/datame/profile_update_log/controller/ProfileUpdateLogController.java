package com.b204.datame.profile_update_log.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.profile_update_log.dto.res.ProfileUpdateLogResponseDto;
import com.b204.datame.profile_update_log.service.ProfileUpdateLogService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/users/profile-update-log")
@RequiredArgsConstructor
@SecurityRequirements
public class ProfileUpdateLogController {
    private final ProfileUpdateLogService profileUpdateLogService;
    @GetMapping
    public ResponseEntity<ApiResponse<List<ProfileUpdateLogResponseDto>>> getProfileUpdateLog(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @RequestParam int limit
            ) {
        List<ProfileUpdateLogResponseDto> response =
                profileUpdateLogService.getProfileUpdateLog(principal.getUserId(), limit);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
