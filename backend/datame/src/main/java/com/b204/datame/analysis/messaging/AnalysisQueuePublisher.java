package com.b204.datame.analysis.messaging;

import com.b204.datame.analysis.exception.AnalysisErrorCode;
import com.b204.datame.analysis.exception.AnalysisException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 분석 큐 발행. 아키텍처 2단계에 해당한다.
 *
 * FastAPI 워커가 BLMOVE로 pending 큐를 대기하므로 반드시 LPUSH로 넣는다.
 * DB 커밋이 끝난 뒤에 호출해야 한다. 커밋 전에 발행하면 워커가 아직 없는 행을 조회한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisQueuePublisher {

    private static final String PENDING_QUEUE = "queue:analysis:pending";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    // 분석 작업을 큐에 등록한다. 실패하면 503으로 응답해 프론트가 재시도하게 한다.
    public void publish(AnalysisQueueMessage message) {
        try {
            String payload = objectMapper.writeValueAsString(message);
            redisTemplate.opsForList().leftPush(PENDING_QUEUE, payload);
        } catch (JacksonException | DataAccessException e) {
            log.error("분석 큐 발행 실패. jobId={}", message.getJobId(), e);
            throw new AnalysisException(AnalysisErrorCode.QUEUE_PUBLISH_FAILED);
        }
    }
}
