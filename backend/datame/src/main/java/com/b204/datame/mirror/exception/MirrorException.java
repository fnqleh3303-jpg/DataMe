package com.b204.datame.mirror.exception;

import lombok.Getter;

/** 저장 계층의 내부 예외를 외부 API 계약에 맞는 Mirror 오류로 변환할 때 사용하는 예외다. */
@Getter
public class MirrorException extends RuntimeException {

    private final MirrorErrorCode errorCode;

    public MirrorException(MirrorErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public MirrorException(MirrorErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
