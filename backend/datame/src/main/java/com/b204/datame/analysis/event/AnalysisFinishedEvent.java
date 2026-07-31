package com.b204.datame.analysis.event;

import com.b204.datame.analysis.domain.JobStatus;

/**
 * 분석 작업이 끝났음을 알리는 이벤트.
 *
 * 분석 도메인은 알림의 존재를 몰라야 한다. 알림 스펙이 바뀌어도 분석 코드는
 * 그대로여야 하고, 알림 저장이 실패해도 상태 저장이 롤백되면 안 된다.
 * CANCELLED은 사용자가 방금 누른 것이라 발행하지 않는다.
 */
public record AnalysisFinishedEvent(
        Long jobId,
        Long userId,
        JobStatus status,
        String errorCode,
        String errorMessage
) {

    public static AnalysisFinishedEvent completed(Long jobId, Long userId) {
        return new AnalysisFinishedEvent(jobId, userId, JobStatus.COMPLETED, null, null);
    }

    public static AnalysisFinishedEvent failed(Long jobId, Long userId, String errorCode, String errorMessage) {
        return new AnalysisFinishedEvent(jobId, userId, JobStatus.FAILED, errorCode, errorMessage);
    }

    public boolean isFailed() {
        return status == JobStatus.FAILED;
    }
}
