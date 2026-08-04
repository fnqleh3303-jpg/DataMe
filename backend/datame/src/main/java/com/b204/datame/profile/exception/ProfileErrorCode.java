package com.b204.datame.profile.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ProfileErrorCode {
    PROFILE_NOT_FOUND(HttpStatus.NOT_FOUND, "프로필을 찾을 수 없습니다."),
    PROFILE_DETAIL_NOT_FOUND(HttpStatus.NOT_FOUND, "프로필 상세 정보를 찾을 수 없습니다."),
    INVALID_PROFILE_DETAIL(HttpStatus.INTERNAL_SERVER_ERROR, "프로필 상세 정보가 올바르지 않습니다."),
    INVALID_RELATION_ID(HttpStatus.BAD_REQUEST, "지원하지 않는 관계 ID입니다."),
    INVALID_PAGINATION(HttpStatus.BAD_REQUEST, "page는 0 이상이고 size는 1 이상 100 이하여야 합니다.");

    private final HttpStatus status; // HTTP 상태 코드
    private final String message; // 에러 설명
}
