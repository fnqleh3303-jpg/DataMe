package com.b204.datame.persona.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** FE가 분기할 수 있도록 친구 AI 대화 실패 원인과 HTTP 상태를 한곳에서 관리한다. */
@Getter
@AllArgsConstructor
public enum PersonaErrorCode {
    INVALID_RELATION_NAME(HttpStatus.BAD_REQUEST, "관계 설명 형식이 올바르지 않습니다."),
    INVALID_OWNER_ID(HttpStatus.BAD_REQUEST, "대상 사용자 ID는 양수여야 합니다."),
    SELF_CHAT_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "자신에게는 친구 AI 대화를 만들 수 없습니다."),
    OWNER_NOT_FOUND(HttpStatus.NOT_FOUND, "대상 사용자를 찾을 수 없습니다."),
    // 공개한 관계가 하나도 없으면 AI가 검색할 대상이 없다. 대화 자체를 시작할 수 없는 상태다.
    // 대화를 만든 뒤 주인이 공개를 껐을 때 메시지 전송이 막히는 것도 이 코드다. 대화 행은 남긴다.
    PROFILE_NOT_PUBLIC(HttpStatus.FORBIDDEN, "상대방이 공개한 프로필이 없습니다."),
    // 공개 설정은 켜져 있지만 아직 분석이 끝나지 않아 참고할 프로필 결과가 없는 경우다.
    OWNER_PROFILE_NOT_FOUND(HttpStatus.UNPROCESSABLE_CONTENT, "상대방의 분석이 완료되지 않았습니다."),

    // 아래는 PERSONA-006 메시지 전송에서 쓴다.
    INVALID_CHAT_ID(HttpStatus.BAD_REQUEST, "대화 ID는 양수여야 합니다."),
    INVALID_QUESTION(HttpStatus.BAD_REQUEST, "질문 형식이 올바르지 않습니다."),
    INVALID_IDEMPOTENCY_KEY(HttpStatus.BAD_REQUEST, "Idempotency-Key는 UUID 형식이어야 합니다."),
    // 존재하지 않는 대화와 남의 대화를 구분해 노출하지 않으려고 같은 코드로 묶는다.
    CHAT_NOT_FOUND(HttpStatus.NOT_FOUND, "대화를 찾을 수 없습니다."),
    GENERATION_IN_PROGRESS(HttpStatus.CONFLICT, "현재 대화의 AI 답변을 생성하고 있습니다."),
    // 같은 Idempotency-Key로 다시 들어온 요청이다. 재시도는 새 키로 보내야 한다.
    MESSAGE_ALREADY_ACCEPTED(HttpStatus.CONFLICT, "이미 접수된 질문입니다. 대화를 다시 불러오세요."),
    // 스레드 풀이 꽉 차 스트림을 열 수 없다. 잠시 후 재시도하면 성공할 수 있다.
    AI_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "동시 생성 한도를 초과했습니다. 잠시 후 다시 시도해 주세요."),
    STORE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "대화 저장소를 일시적으로 사용할 수 없습니다."),
    INVALID_STORE_STATE(HttpStatus.INTERNAL_SERVER_ERROR, "대화 저장 상태가 올바르지 않습니다."),

    // 아래는 PERSONA-003·004·005 목록·상세 조회에서 쓴다.
    // 대화 ID 검증(INVALID_CHAT_ID)과 참여자가 아닌 접근(CHAT_NOT_FOUND), 저장소 장애는 위를 그대로 쓴다.
    INVALID_CHAT_TYPE(HttpStatus.BAD_REQUEST, "조회 유형은 receive 또는 send여야 합니다."),
    // 커서와 조회 개수를 한 코드로 묶는다. 둘 다 클라이언트가 잘못 만든 페이지 요청이라 대응이 같다.
    INVALID_PAGINATION(HttpStatus.BAD_REQUEST, "페이지 요청 값이 올바르지 않습니다.");

    private final HttpStatus status;
    private final String message;
}
