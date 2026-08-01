package com.b204.datame.profile.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.profile.dto.res.ProfileResponseDto;
import com.b204.datame.profile.dto.res.RelationTraitComparisonResponseDto;
import com.b204.datame.profile.dto.res.SpectrumResponseDto;
import com.b204.datame.profile.dto.res.WordHabitsResponseDto;
import com.b204.datame.profile.service.ProfileDetailService;
import com.b204.datame.profile.service.ProfileQueryService;
import com.b204.datame.profile.service.WordHabitQueryService;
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
    private final ProfileDetailService profileDetailService;
    private final WordHabitQueryService wordHabitQueryService;

    @GetMapping
    public ResponseEntity<ApiResponse<ProfileResponseDto>> getOverallProfile(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileQueryService.getOverallProfile(principal.getUserId())
        ));
    }

    @GetMapping("/relations/{relationId}")
    public ResponseEntity<ApiResponse<ProfileResponseDto>> getRelationProfile(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long relationId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileQueryService.getRelationProfile(principal.getUserId(), relationId)
        ));
    }

    @GetMapping("/relations/{relationId}/spectrum")
    public ResponseEntity<ApiResponse<SpectrumResponseDto>> getConversationStyleSpectrum(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long relationId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileDetailService.getSpectrum(principal.getUserId(), relationId)
        ));
    }

    @GetMapping("/relations/{relationId}/word-habits")
    public ResponseEntity<ApiResponse<WordHabitsResponseDto>> getWordHabits(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long relationId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                wordHabitQueryService.getWordHabits(principal.getUserId(), relationId)
        ));
    }

    @GetMapping("/relations/{relationId}/comparison")
    public ResponseEntity<ApiResponse<RelationTraitComparisonResponseDto>> getRelationComparison(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long relationId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileDetailService.getRelationComparison(principal.getUserId(), relationId)
        ));
    }
}
