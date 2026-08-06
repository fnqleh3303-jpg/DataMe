package com.b204.datame.public_request.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum PublicRequestErrorCode {
    ALREADY_RESPONED_REQUEST(HttpStatus.BAD_REQUEST, "이미 응답한 공개 요청입니다."),
    INVALID_MESSAGE_RANGE(HttpStatus.BAD_REQUEST, "잘못된 메시지 범위입니다."),
    CHAT_NOT_FOUND(HttpStatus.NOT_FOUND, "대화를 찾을 수 없습니다."),
    CHAT_PARTICIPANT_WITHDRAWN(HttpStatus.GONE, "대화 상대방이 탈퇴하여 공개 요청을 생성할 수 없습니다."),
    INVALID_APPROVER(HttpStatus.BAD_REQUEST, "승인자가 대화 상대방과 일치하지 않습니다."),
    ANONYMITY_REQUIRED(HttpStatus.BAD_REQUEST, "익명으로 진행한 대화는 익명으로만 공개할 수 있습니다."),
    MESSAGE_STORE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "대화 메시지 저장소를 일시적으로 사용할 수 없습니다."),
    REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "공개 요청을 찾을 수 없습니다."),
    NOT_REQUEST_APPROVER(HttpStatus.FORBIDDEN, "해당 공개 요청에 응답할 권한이 없습니다."),
    NOT_REQUEST_REQUESTER(HttpStatus.FORBIDDEN, "해당 공개 요청을 취소할 권한이 없습니다.");

    private final HttpStatus status;
    private final String message;

}
