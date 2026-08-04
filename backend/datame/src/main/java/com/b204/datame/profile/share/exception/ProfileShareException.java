package com.b204.datame.profile.share.exception;

import lombok.Getter;

@Getter
public class ProfileShareException extends RuntimeException {

    private final ProfileShareErrorCode errorCode;

    public ProfileShareException(ProfileShareErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
