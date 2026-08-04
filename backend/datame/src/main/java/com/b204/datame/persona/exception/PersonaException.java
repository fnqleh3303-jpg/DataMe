package com.b204.datame.persona.exception;

import lombok.Getter;

/** 검증·조회 계층의 내부 예외를 외부 API 계약에 맞는 친구 AI 대화 오류로 변환할 때 사용하는 예외다. */
@Getter
public class PersonaException extends RuntimeException {

    private final PersonaErrorCode errorCode;

    public PersonaException(PersonaErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public PersonaException(PersonaErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
