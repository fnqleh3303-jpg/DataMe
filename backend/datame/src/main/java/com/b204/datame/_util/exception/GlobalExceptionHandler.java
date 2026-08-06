package com.b204.datame._util.exception;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.storage.Exception.StorageException;
import com.b204.datame.mirror.exception.MirrorException;
import com.b204.datame.persona.exception.PersonaException;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.share.exception.ProfileShareException;
import com.b204.datame.analysis.exception.AnalysisException;
import com.b204.datame.public_request.exception.PublicRequestException;
import com.b204.datame.user.Exception.UserException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("잘못된 요청: {}", e.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.error(400, e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldError() != null
                ? e.getBindingResult().getFieldError().getDefaultMessage()
                : "잘못된 요청입니다.";
        log.warn("유효성 검증 실패: {}", message);
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), message));
    }

    // 숫자형 경로·쿼리 파라미터에 문자열이 들어오면 내부 변환 오류를 노출하지 않고 400으로 응답한다.
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("요청 파라미터 타입 불일치: {}", e.getName());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), "요청 파라미터의 형식이 올바르지 않습니다."));
    }

    // 본문을 읽지 못한 경우. 잘못된 JSON, 타입 불일치, 정의되지 않은 enum 값이 여기로 온다.
    // 예외 메시지에 요청 본문 조각과 내부 클래스명이 담기므로 로그에만 남긴다.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("요청 본문을 읽을 수 없음: {}", e.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), "요청 본문의 형식이 올바르지 않습니다."));
    }

    // 유저 예외 처리
    @ExceptionHandler(UserException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(UserException e) {
        log.warn("유저에서 예외 발생: {}", e.getErrorCode().getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.error(e.getErrorCode().getStatus().value(), e.getErrorCode().getMessage()));
    }

    @ExceptionHandler(ProfileException.class)
    public ResponseEntity<ApiResponse<Void>> handleProfileException(ProfileException e) {
        log.warn("프로필 조회 실패: {}", e.getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.error(e.getErrorCode().getStatus().value(), e.getErrorCode().getMessage()));
    }

    @ExceptionHandler(ProfileShareException.class)
    public ResponseEntity<ApiResponse<Void>> handleProfileShareException(ProfileShareException e) {
        log.warn("프로필 공유 설정 요청 실패: {}", e.getErrorCode().getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.error(
                        e.getErrorCode().getStatus().value(),
                        e.getErrorCode().getMessage()
                ));
    }

    @ExceptionHandler(MirrorException.class)
    public ResponseEntity<ApiResponse<Void>> handleMirrorException(MirrorException e) {
        log.warn("나와의 AI 채팅 요청 실패: {}", e.getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.error(e.getErrorCode().getStatus().value(), e.getErrorCode().getMessage()));
    }

    @ExceptionHandler(PersonaException.class)
    public ResponseEntity<ApiResponse<Void>> handlePersonaException(PersonaException e) {
        log.warn("친구 AI 대화 요청 실패: {}", e.getErrorCode().getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                // SSE 엔드포인트는 Accept 가 text/event-stream 이라 협상에 맡기면 JSON 을 쓸 수 없다.
                // 형식을 직접 지정해 협상을 건너뛴다.
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.error(e.getErrorCode().getStatus().value(), e.getErrorCode().getMessage()));
    }

    // 분석 예외 처리
    @ExceptionHandler(AnalysisException.class)
    public ResponseEntity<ApiResponse<Void>> handleAnalysis(AnalysisException e) {
        log.warn("분석에서 예외 발생: {}", e.getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.error(e.getErrorCode().getStatus().value(), e.getErrorCode().getMessage()));
    }

    // 저장소 예외 처리
    @ExceptionHandler(StorageException.class)
    public ResponseEntity<ApiResponse<Void>> handleAnalysis(StorageException e) {
        log.warn("파일 저장소에서 예외 발생: {}", e.getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.error(e.getErrorCode().getStatus().value(), e.getErrorCode().getMessage()));
    }

    // 공개 요청 예외 처리
    @ExceptionHandler(PublicRequestException.class)
    public ResponseEntity<ApiResponse<Void>> handlePublicRequest(PublicRequestException e) {
        log.warn("공개 요청에서 예외 발생: {}", e.getMessage());
        return ResponseEntity
                .status(e.getErrorCode().getStatus())
                .body(ApiResponse.error(e.getErrorCode().getStatus().value(), e.getErrorCode().getMessage()));
    }
    // 전역 예외 핸들러
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception e) {
        log.error("Exception 발생: ", e);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(HttpStatus.INTERNAL_SERVER_ERROR.value(), "INTERNAL_SERVER_ERROR"));
    }
}
