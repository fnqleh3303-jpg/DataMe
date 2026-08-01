package com.b204.datame.notification.listener;

import com.b204.datame.analysis.event.AnalysisFinishedEvent;
import com.b204.datame.notification.domain.NotificationType;
import com.b204.datame.notification.service.NotificationCommandService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 분석 종료를 알림으로 바꾼다.
 *
 * 분석 도메인이 알림을 직접 호출하지 않으므로, 문구나 조건이 바뀌면 이 파일만 고치면 된다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisFinishedNotificationListener {

    private static final String COMPLETED_TITLE = "분석이 완료되었어요";
    private static final String COMPLETED_CONTENT = "새로 만들어진 프로필을 확인해보세요.";

    private static final String FAILED_TITLE = "분석에 실패했어요";
    private static final String FAILED_FALLBACK_CONTENT = "잠시 후 다시 시도해주세요.";

    // TODO 프론트 라우트 확정 후 실제 경로로 교체
    // 완료 알림은 작업별 결과 확인 화면으로 보낸다. 거기서 프로필 상세로 이어진다.
    private static final String RESULT_LINK_FORMAT = "/analysis/%d/result";
    private static final String ANALYSIS_LINK = "/analysis";

    private final NotificationCommandService notificationCommandService;

    // 상태 저장이 커밋된 뒤에 실행한다. 롤백된 상태로 알림이 나가면 안 된다.
    // TODO setting 테이블이 생기면 analysis_alert가 켜져 있을 때만 저장하도록 조건을 건다.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleAnalysisFinished(AnalysisFinishedEvent event) {
        try {
            if (event.isFailed()) {
                notificationCommandService.create(
                        event.userId(),
                        NotificationType.ANALYSIS_FAILED,
                        FAILED_TITLE,
                        resolveFailedContent(event.errorMessage()),
                        ANALYSIS_LINK
                );
                return;
            }

            notificationCommandService.create(
                    event.userId(),
                    NotificationType.ANALYSIS_COMPLETED,
                    COMPLETED_TITLE,
                    COMPLETED_CONTENT,
                    RESULT_LINK_FORMAT.formatted(event.jobId())
            );
        } catch (RuntimeException e) {
            // 알림이 실패해도 분석 상태는 이미 저장됐다. 되돌리지 않고 기록만 남긴다.
            log.error("분석 완료 알림 저장 실패. jobId={}, userId={}", event.jobId(), event.userId(), e);
        }
    }

    // 워커가 보낸 실패 사유를 그대로 보여준다. 없으면 일반 문구로 대체한다.
    private String resolveFailedContent(String errorMessage) {
        if (errorMessage == null || errorMessage.isBlank()) {
            return FAILED_FALLBACK_CONTENT;
        }
        return errorMessage;
    }
}
