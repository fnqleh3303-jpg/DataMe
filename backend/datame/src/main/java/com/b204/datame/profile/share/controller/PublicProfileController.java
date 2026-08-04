package com.b204.datame.profile.share.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse;
import com.b204.datame.profile.share.service.PublicProfileQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users/{userId}/public-profile")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(
        name = "공개 프로필",
        description = "공유 링크를 가진 방문자가 공개된 관계 프로필을 조회하는 익명 API"
)
public class PublicProfileController {

    private final PublicProfileQueryService publicProfileQueryService;

    /** 공개 설정된 관계 중 요청 관계 또는 기본 관계의 프로필을 반환한다. */
    @Operation(
            summary = "방문자 공개 프로필 조회",
            description = "인증 없이 공개된 관계 프로필만 조회합니다. "
                    + "relationId를 생략하면 overall 또는 첫 공개 관계를 선택합니다."
    )
    @ApiResponses(
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "조회 성공"
            )
    )
    @GetMapping
    public ResponseEntity<ApiResponse<PublicProfileResponse>> getPublicProfile(
            @PathVariable Long userId,
            @RequestParam(required = false) Long relationId,
            HttpServletResponse servletResponse
    ) {
        // 서비스가 403/404를 반환해도 이전 공개 상태가 캐시되지 않도록 호출 전에 설정한다.
        servletResponse.setHeader(
                HttpHeaders.CACHE_CONTROL,
                CacheControl.noStore().getHeaderValue()
        );
        PublicProfileResponse response = publicProfileQueryService
                .getPublicProfile(userId, relationId);

        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
