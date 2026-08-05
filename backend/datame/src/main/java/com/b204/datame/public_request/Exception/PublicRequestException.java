package com.b204.datame.public_request.Exception;

import lombok.Getter;

@Getter
public class PublicRequestException extends RuntimeException {
    private final PublicRequestErrorCode errorCode;

    public PublicRequestException(PublicRequestErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
