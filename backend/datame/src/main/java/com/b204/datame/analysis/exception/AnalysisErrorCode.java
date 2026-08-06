package com.b204.datame.analysis.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum AnalysisErrorCode {
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "분석 작업을 찾을 수 없습니다."),
    JOB_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "이미 제출된 분석 작업입니다."),
    RELATION_NOT_FOUND(HttpStatus.BAD_REQUEST, "존재하지 않는 관계입니다."),
    OVERALL_RELATION_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "종합 프로필은 직접 분석할 수 없습니다."),
    INVALID_PAYLOAD_ENCODING(HttpStatus.BAD_REQUEST, "암호화 데이터가 올바른 base64 형식이 아닙니다."),
    INVALID_IV_LENGTH(HttpStatus.BAD_REQUEST, "IV는 12바이트여야 합니다."),
    PAYLOAD_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "분석할 수 있는 최대 용량을 초과했습니다."),
    QUEUE_PUBLISH_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "분석 요청을 접수할 수 없습니다. 잠시 후 다시 시도해주세요."),
    JOB_ID_MISMATCH(HttpStatus.BAD_REQUEST, "경로와 본문의 jobId가 일치하지 않습니다."),
    JOB_OWNER_MISMATCH(HttpStatus.BAD_REQUEST, "분석 작업의 소유자와 일치하지 않습니다."),
    JOB_RELATION_MISMATCH(HttpStatus.BAD_REQUEST, "분석 작업의 관계와 일치하지 않습니다.");

    private final HttpStatus status; // HTTP 상태 코드
    private final String message;   // 에러 설명
}
