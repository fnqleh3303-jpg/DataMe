package com.b204.datame.notification.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum NotificationErrorCode {
    NOT_EXISTS_NOTIFICATION(HttpStatus.BAD_REQUEST, "존재하지 않는 알림입니다."),
    UNAUTHORIZED_NOTIFICATION(HttpStatus.UNAUTHORIZED, "권한이 없습니다.");
    private final HttpStatus status;
    private final String message;
}
