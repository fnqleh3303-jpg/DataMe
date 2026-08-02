package com.b204.datame._util.storage.Exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum StorageErrorCode {
    BLANK_FILE(HttpStatus.BAD_REQUEST, "파일이 비어있습니다."),
    INVALID_FILE_NAME(HttpStatus.BAD_REQUEST, "파일 이름이 없거나 유효하지 않습니다."),
    INVALID_FILE_EXTENSION(HttpStatus.BAD_REQUEST, "파일 확장자가 유효하지 않습니다."),
    INVALID_FILE_SIZE(HttpStatus.BAD_REQUEST, "유효한 파일 용량을 초과했습니다."),
    CANNOT_READ_FILE(HttpStatus.INTERNAL_SERVER_ERROR, "파일 업로드 중 파일을 읽을 수 없습니다."),
    FAILED_FILE_UPLOAD(HttpStatus.INTERNAL_SERVER_ERROR, "파일 업로드에 실패했습니다.");

    private final HttpStatus status;
    private final String message;
}
