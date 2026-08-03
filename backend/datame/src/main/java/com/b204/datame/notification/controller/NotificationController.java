package com.b204.datame.notification.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.notification.dto.res.NotificationResponseDto;
import com.b204.datame.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<NotificationResponseDto>>> getAllNotification(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
            ) {
        List<NotificationResponseDto> res = notificationService.getAllUserNotification(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success(res));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> readNotification(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long notificationId
    ) {
        notificationService.readNotification(principal.getUserId(), notificationId);
        return ResponseEntity.ok(ApiResponse.success("읽었습니다."));
    }
    @PatchMapping("read-all")
    public ResponseEntity<ApiResponse<Void>> readNotification(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        notificationService.readAllNotification(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success("전부 읽었습니다."));
    }

    @DeleteMapping("/{notificationId}")
    public ResponseEntity<ApiResponse<Void>> deleteNotification(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long notificationId
    ) {
        notificationService.deleteNotification(principal.getUserId(), notificationId);
        return ResponseEntity.ok(ApiResponse.success("읽었습니다."));
    }
}
