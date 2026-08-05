package com.b204.datame.persona.ai;

import lombok.Getter;

/**
 * FastAPI 답변 생성이 실패했음을 나타낸다.
 *
 * <p>이 예외가 나오는 시점에는 이미 SSE 응답이 시작되어 있다. HTTP 상태 코드로는 알릴 수 없으므로
 * 스트림을 소비하는 쪽이 이 예외를 잡아 error 이벤트로 변환해 방문자에게 내보낸다.</p>
 *
 * <p>{@code errorCode}는 두 곳에서 온다. FastAPI가 error 이벤트로 보낸 값(예: {@code LLM_FAILED})을
 * 그대로 전달하거나, 호출 실패·형식 오류처럼 BE가 판단한 원인을 자체 코드로 붙인다.</p>
 */
@Getter
public class PersonaAiStreamException extends RuntimeException {

    private final String errorCode;

    public PersonaAiStreamException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public PersonaAiStreamException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
