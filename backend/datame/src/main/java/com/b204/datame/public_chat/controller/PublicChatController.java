package com.b204.datame.public_chat.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.public_chat.dto.res.PublicChatListItemResponseDto;
import com.b204.datame.public_chat.dto.res.PublicChatMessageResponseDto;
import com.b204.datame.public_chat.service.PublicChatQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/users/{userId}/public-chats")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "공개 대화", description = "승인된 공개 대화를 조회하는 익명 API")
public class PublicChatController {

    private final PublicChatQueryService publicChatQueryService;

    @Operation(summary = "사용자의 공개 대화 목록 조회")
    @GetMapping
    public ResponseEntity<ApiResponse<List<PublicChatListItemResponseDto>>> getPublicChats(
            @PathVariable Long userId
    ) {
        List<PublicChatListItemResponseDto> response = publicChatQueryService
                .getApprovedPublicChats(userId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "공개 대화 메시지 상세 조회")
    @GetMapping("/{publicChatId}")
    public ResponseEntity<ApiResponse<List<PublicChatMessageResponseDto>>> getPublicChatMessages(
            @PathVariable Long userId,
            @PathVariable Long publicChatId
    ) {
        List<PublicChatMessageResponseDto> response = publicChatQueryService
                .getApprovedPublicChatMessages(userId, publicChatId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
    @Operation(summary = "공개 대화 메시지 삭제")
    @DeleteMapping("/{publicChatId}")
    public ResponseEntity<ApiResponse<Void>> deletePublicChatMessages(
            @PathVariable Long userId,
            @PathVariable Long publicChatId,
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
            ) {
        publicChatQueryService.deletePublicChatMessages(principal.getUserId(), userId, publicChatId);
        return ResponseEntity.ok(ApiResponse.success("공개 대화 삭제 성공했습니다."));
    }
}
