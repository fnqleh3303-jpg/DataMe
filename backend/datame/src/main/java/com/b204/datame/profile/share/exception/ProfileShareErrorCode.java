package com.b204.datame.profile.share.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ProfileShareErrorCode {
    INVALID_RELATION_ID(HttpStatus.BAD_REQUEST, "지원하지 않는 관계 ID입니다."),
    DUPLICATE_RELATION_ID(HttpStatus.BAD_REQUEST, "같은 관계 ID를 중복해서 변경할 수 없습니다."),
    PROFILE_PRIVATE(HttpStatus.FORBIDDEN, "사용자가 비공개한 프로필입니다."),
    SHARED_PROFILE_NOT_FOUND(HttpStatus.NOT_FOUND, "공유 프로필을 찾을 수 없습니다."),
    PROFILE_NOT_READY(HttpStatus.CONFLICT, "해당 관계의 프로필 분석이 완료되지 않았습니다."),
    PROFILE_SHARE_SETTING_CONFLICT(HttpStatus.CONFLICT, "동시에 설정이 변경되었습니다. 다시 조회한 후 재시도해 주세요.");

    private final HttpStatus status;
    private final String message;
}
