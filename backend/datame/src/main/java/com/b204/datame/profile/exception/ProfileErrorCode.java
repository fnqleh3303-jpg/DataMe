package com.b204.datame.profile.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ProfileErrorCode {
    PROFILE_NOT_FOUND(HttpStatus.NOT_FOUND, "프로필을 찾을 수 없습니다."),
    INVALID_RELATION_TYPE(HttpStatus.BAD_REQUEST, "지원하지 않는 관계 유형입니다.");

    private final HttpStatus status; // HTTP 상태 코드
    private final String message; // 에러 설명
}
