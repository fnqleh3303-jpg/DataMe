package com.b204.datame.analysis.messaging;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 분석 큐 메시지. FastAPI 워커와의 계약이다.
 *
 * analysis-queue-message.schema.json이 이 4개 필드만 허용한다(additionalProperties: false).
 * 필드를 추가하면 워커가 메시지를 거부하므로 스키마와 함께 변경해야 한다.
 */
@Getter
@AllArgsConstructor
public class AnalysisQueueMessage {

    private Long jobId;
    private Long userId;
    private Long relationId;
    private String ownerName;

    public static AnalysisQueueMessage from(AnalysisJobEntity entity, String ownerName) {
        return new AnalysisQueueMessage(
                entity.getId(), entity.getUserId(), entity.getRelationId(), ownerName
        );
    }
}
