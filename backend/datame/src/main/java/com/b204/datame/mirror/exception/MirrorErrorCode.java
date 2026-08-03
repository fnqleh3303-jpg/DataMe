package com.b204.datame.mirror.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** FE가 분기할 수 있도록 나와의 AI 채팅 실패 원인과 HTTP 상태를 한곳에서 관리한다. */
@Getter
@AllArgsConstructor
public enum MirrorErrorCode {
    INVALID_QUESTION(HttpStatus.BAD_REQUEST, "질문 형식이 올바르지 않습니다."),
    INVALID_IDEMPOTENCY_KEY(HttpStatus.BAD_REQUEST, "Idempotency-Key는 UUID 형식이어야 합니다."),
    INVALID_CHAT_ID(HttpStatus.BAD_REQUEST, "대화 ID는 양수여야 합니다."),
    INVALID_PAGINATION(HttpStatus.BAD_REQUEST, "페이지 조회 조건이 올바르지 않습니다."),
    CHAT_NOT_FOUND(HttpStatus.NOT_FOUND, "대화를 찾을 수 없습니다."),
    GENERATION_IN_PROGRESS(HttpStatus.CONFLICT, "현재 대화의 AI 답변을 생성하고 있습니다."),
    IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT, "Idempotency-Key가 다른 요청에서 이미 사용되었습니다."),
    STORE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "채팅 저장소를 일시적으로 사용할 수 없습니다."),
    INVALID_STORE_STATE(HttpStatus.INTERNAL_SERVER_ERROR, "채팅 저장 상태가 올바르지 않습니다.");

    private final HttpStatus status;
    private final String message;
}
