package com.b204.datame.analysis.dto.req;

import com.b204.datame.analysis.domain.JobStatus;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.EnumSet;
import java.util.Set;

/**
 * FastAPI 워커가 보내는 상태 콜백.
 * 계약은 아키텍처의 analysis-status-callback.schema.json이다.
 */
@RequiredArgsConstructor
@Getter
public class AnalysisStatusCallbackRequest {

    // 워커가 보낼 수 있는 상태. 나머지 전이는 Spring이 직접 쓴다.
    private static final Set<JobStatus> ALLOWED_STATUSES = EnumSet.of(
            JobStatus.VALIDATING,
            JobStatus.PARSING,
            JobStatus.ANALYZING,
            JobStatus.REVIEW_REQUIRED,
            JobStatus.FAILED
    );

    @NotNull(message = "jobId는 필수 입력 값입니다.")
    private Long jobId;

    @NotNull(message = "status는 필수 입력 값입니다.")
    private JobStatus status;

    // 계약상 필수라 받지만 저장하지 않는다. 진행률을 표시할 화면이 없다.
    @NotNull(message = "progress는 필수 입력 값입니다.")
    @Min(value = 0, message = "progress는 0 이상이어야 합니다.")
    @Max(value = 100, message = "progress는 100 이하여야 합니다.")
    private Integer progress;

    // 워커가 보낸 값을 해석하지 않고 그대로 저장한다.
    @Size(max = 30, message = "errorCode는 30자를 넘을 수 없습니다.")
    private String errorCode;

    // 알림 본문으로만 쓴다. analysis_job에는 저장하지 않는다.
    private String errorMessage;

    // 스키마의 additionalProperties: false를 이 계약에만 적용한다.
    // @JsonIgnoreProperties(ignoreUnknown = false)는 어노테이션 기본값과 구분되지 않아
    // 전역 설정을 이기지 못하고, 전역 설정을 바꾸면 다른 도메인 요청까지 영향을 받는다.
    @JsonAnySetter
    private void rejectUnknownField(String name, Object value) {
        throw new IllegalArgumentException("정의되지 않은 필드입니다: " + name);
    }

    @AssertTrue(message = "워커가 보낼 수 없는 status입니다.")
    public boolean isAllowedStatus() {
        return status == null || ALLOWED_STATUSES.contains(status);
    }

    // FAILED일 때만 오류 정보를 받는다. 그 외에 오면 계약 위반이다.
    @AssertTrue(message = "errorCode와 errorMessage는 FAILED일 때만 함께 보내야 합니다.")
    public boolean isErrorFieldsConsistent() {
        if (status == JobStatus.FAILED) {
            return errorCode != null && errorMessage != null;
        }
        return errorCode == null && errorMessage == null;
    }
}
