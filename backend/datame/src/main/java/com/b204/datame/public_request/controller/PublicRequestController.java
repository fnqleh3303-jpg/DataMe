package com.b204.datame.public_request.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.public_request.dto.req.PublicRequestCreateRequestDto;
import com.b204.datame.public_request.dto.res.PublicRequestInfoResponseDto;
import com.b204.datame.public_request.service.PublicRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class PublicRequestController {
    private final PublicRequestService publicRequestService;

    @GetMapping("/public-requests/sent")
    public ResponseEntity<ApiResponse<List<PublicRequestInfoResponseDto>>> getSentPublicRequests(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        List<PublicRequestInfoResponseDto> res = publicRequestService.getSentPublicRequests(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success(res));
    }

    @GetMapping("/public-requests/received")
    public ResponseEntity<ApiResponse<List<PublicRequestInfoResponseDto>>> getReceivedPublicRequests(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        List<PublicRequestInfoResponseDto> res = publicRequestService.getReceivedPublicRequests(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success(res));
    }

    @PostMapping("/persona-chats/{chatId}/public-requests")
    public ResponseEntity<ApiResponse<PublicRequestInfoResponseDto>> createPublicRequest(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long chatId,
            @Valid @RequestBody PublicRequestCreateRequestDto request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                publicRequestService.createPublicRequest(principal.getUserId(), chatId, request)
        ));
    }

    @PostMapping("/public-requests/{requestId}/approve")
    public ResponseEntity<ApiResponse<PublicRequestInfoResponseDto>> approvePublicRequest(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable long requestId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                publicRequestService.approvePublicRequest(
                        principal.getUserId(),
                        requestId
                )
        ));
    }

    @PostMapping("/public-requests/{requestId}/reject")
    public ResponseEntity<ApiResponse<PublicRequestInfoResponseDto>> rejectPublicRequest(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable long requestId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                publicRequestService.rejectPublicRequest(principal.getUserId(), requestId)
        ));
    }

    @DeleteMapping("/public-requests/{requestId}")
    public ResponseEntity<ApiResponse<Void>> cancelPublicRequest(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable long requestId
    ) {
        publicRequestService.cancelPublicRequest(principal.getUserId(), requestId);
        return ResponseEntity.ok(ApiResponse.success("공개 대화 요청을 취소했습니다."));
    }
}
