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
    PROFILE_NOT_PUBLIC(HttpStatus.FORBIDDEN, "상대방이 공개한 프로필이 없습니다."),
    // 공개 설정은 켜져 있지만 아직 분석이 끝나지 않아 참고할 프로필 결과가 없는 경우다.
    OWNER_PROFILE_NOT_FOUND(HttpStatus.UNPROCESSABLE_CONTENT, "상대방의 분석이 완료되지 않았습니다.");

    private final HttpStatus status;
    private final String message;
}
