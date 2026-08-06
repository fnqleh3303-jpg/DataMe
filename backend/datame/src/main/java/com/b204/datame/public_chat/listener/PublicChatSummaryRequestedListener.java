package com.b204.datame.public_chat.listener;

import com.b204.datame.public_chat.config.PublicChatSummaryAsyncConfig;
import com.b204.datame.public_chat.domain.PublicChatSummaryFailureCode;
import com.b204.datame.public_chat.event.PublicChatSummaryRequestedEvent;
import com.b204.datame.public_chat.service.PublicChatSummaryProcessor;
import com.b204.datame.public_chat.service.PublicChatSummaryResultService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
public class PublicChatSummaryRequestedListener {
    private final ThreadPoolTaskExecutor summaryExecutor;
    private final PublicChatSummaryProcessor processor;
    private final PublicChatSummaryResultService resultService;

    public PublicChatSummaryRequestedListener(
            @Qualifier(PublicChatSummaryAsyncConfig.SUMMARY_EXECUTOR)
            ThreadPoolTaskExecutor summaryExecutor,
            PublicChatSummaryProcessor processor,
            PublicChatSummaryResultService resultService
    ) {
        this.summaryExecutor = summaryExecutor;
        this.processor = processor;
        this.resultService = resultService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(PublicChatSummaryRequestedEvent event) {
        try {
            summaryExecutor.execute(() -> processor.process(event.publicRequestId()));
        } catch (TaskRejectedException exception) {
            log.error("공개 대화 요약 실행기 포화. requestId={}", event.publicRequestId(), exception);
            resultService.fail(
                    event.publicRequestId(),
                    PublicChatSummaryFailureCode.EXECUTOR_REJECTED
            );
        }
    }
}
