package com.b204.datame.notification.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public class NotificationException extends RuntimeException{
    private final NotificationErrorCode errorCode;
}
