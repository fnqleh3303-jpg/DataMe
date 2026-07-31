package com.b204.datame.profile.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.profile.dto.res.ProfileResponseDto;
import com.b204.datame.profile.service.ProfileQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/profiles/me")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileQueryService profileQueryService;

    @GetMapping
    public ResponseEntity<ApiResponse<ProfileResponseDto>> getOverallProfile(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileQueryService.getOverallProfile(principal.getUserId())
        ));
    }

    @GetMapping("/relations/{relationType}")
    public ResponseEntity<ApiResponse<ProfileResponseDto>> getRelationProfile(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable String relationType
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileQueryService.getRelationProfile(principal.getUserId(), relationType)
        ));
    }
}
