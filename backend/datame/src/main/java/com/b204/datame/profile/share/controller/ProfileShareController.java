package com.b204.datame.profile.share.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.profile.share.dto.req.ProfileShareSettingsUpdateRequest;
import com.b204.datame.profile.share.dto.res.ProfileShareSettingsResponse;
import com.b204.datame.profile.share.service.ProfileShareSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/profile-shares/me")
@RequiredArgsConstructor
@Tag(
        name = "프로필 공유 설정",
        description = "로그인 사용자의 관계별 프로필 공개 여부를 조회하고 변경하는 API"
)
public class ProfileShareController {

    private final ProfileShareSettingService profileShareSettingService;

    /** 설정 행이 아직 없어도 관계 6종을 모두 비공개 상태로 반환한다. */
    @Operation(
            summary = "내 프로필 공유 설정 조회",
            description = "공유 상대 경로와 관계별 공개 여부, 프로필 존재 여부를 조회합니다."
    )
    @ApiResponses(
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "조회 성공"
            )
    )
    @GetMapping
    public ResponseEntity<ApiResponse<ProfileShareSettingsResponse>> getMySettings(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileShareSettingService.getSettings(principal.getUserId())
        ));
    }

    /** 요청에 포함된 관계만 변경하고, 변경 후 전체 설정 상태를 반환한다. */
    @Operation(
            summary = "내 프로필 공유 설정 변경",
            description = "한 관계 또는 여러 관계를 한 트랜잭션으로 변경합니다. "
                    + "프로필이 없는 관계는 공개할 수 없습니다."
    )
    @ApiResponses(
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "변경 성공"
            )
    )
    @PatchMapping
    public ResponseEntity<ApiResponse<ProfileShareSettingsResponse>> updateMySettings(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody ProfileShareSettingsUpdateRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                profileShareSettingService.updateSettings(principal.getUserId(), request)
        ));
    }
}
