package com.b204.datame.mirror.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.mirror.dto.res.MirrorChatSummaryResponse;
import com.b204.datame.mirror.service.MirrorChatQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/mirror-chats")
@RequiredArgsConstructor
@Tag(
        name = "나와의 AI 채팅",
        description = "사용자 프로필과 이전 대화를 바탕으로 나를 닮은 AI와 대화하는 API"
)
public class MirrorChatQueryController {

    private final MirrorChatQueryService mirrorChatQueryService;

    /** 인증 사용자의 대화 목록을 마지막 메시지 시각의 내림차순으로 조회한다. */
    @Operation(
            summary = "이전 대화 목록 조회",
            description = "대화 제목, 최신 메시지 미리보기, 마지막 메시지 시각과 읽지 않음 여부를 조회합니다."
    )
    @GetMapping
    public ResponseEntity<ApiResponse<List<MirrorChatSummaryResponse>>> getChats(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @RequestParam(defaultValue = "0") long offset,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                mirrorChatQueryService.getChats(principal.getUserId(), offset, limit)
        ));
    }
}
