package com.b204.datame.profile.exception;

import lombok.Getter;

@Getter
public class ProfileException extends RuntimeException {

    private final ProfileErrorCode errorCode;

    public ProfileException(ProfileErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
