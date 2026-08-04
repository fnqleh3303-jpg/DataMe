package com.b204.datame.mirror.ai;

import lombok.Getter;

/**
 * FastAPI 답변 생성이 실패했음을 나타낸다.
 *
 * <p>이미 SSE 응답이 시작된 뒤에 발생하므로 HTTP 상태로 바꿀 수 없다. 서비스는 이 예외를
 * error 이벤트로 변환해 클라이언트에 내보내고 작업을 FAILED로 만든다.</p>
 */
@Getter
public class MirrorAiStreamException extends RuntimeException {

    private final String errorCode;

    public MirrorAiStreamException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public MirrorAiStreamException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
