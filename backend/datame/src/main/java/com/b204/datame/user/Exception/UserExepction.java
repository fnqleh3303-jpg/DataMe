package com.b204.datame.user.Exception;


import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public class UserExepction extends RuntimeException {
    private final UserErrorCode errorCode;
}
