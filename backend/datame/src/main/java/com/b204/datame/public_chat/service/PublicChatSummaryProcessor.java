package com.b204.datame.public_chat.service;

import com.b204.datame.public_chat.ai.PublicChatSummaryClient;
import com.b204.datame.public_chat.ai.PublicChatSummaryException;
import com.b204.datame.public_chat.ai.PublicChatSummaryRequest;
import com.b204.datame.public_chat.ai.PublicChatSummaryResponse;
import com.b204.datame.public_chat.domain.PublicChatSummaryFailureCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PublicChatSummaryProcessor {
    private final PublicChatSummaryTargetReader targetReader;
    private final PublicChatSummaryClient summaryClient;
    private final PublicChatSummaryResultService resultService;

    public void process(long publicRequestId) {
        try {
            PublicChatSummaryRequest request = targetReader.read(publicRequestId);
            PublicChatSummaryResponse response = summaryClient.generate(request);
            resultService.complete(publicRequestId, response);
        } catch (PublicChatSummaryException exception) {
            log.error(
                    "공개 대화 요약 생성 실패. requestId={}, errorCode={}",
                    publicRequestId,
                    exception.getErrorCode()
            );
            recordFailure(publicRequestId, exception.getErrorCode());
        } catch (RuntimeException exception) {
            log.error("공개 대화 요약 처리 중 예기치 않은 오류. requestId={}", publicRequestId, exception);
            recordFailure(publicRequestId, PublicChatSummaryFailureCode.INTERNAL_ERROR);
        }
    }

    private void recordFailure(long publicRequestId, PublicChatSummaryFailureCode errorCode) {
        try {
            resultService.fail(publicRequestId, errorCode);
        } catch (RuntimeException exception) {
            log.error(
                    "공개 대화 요약 실패 상태 저장 중 오류. requestId={}, errorCode={}",
                    publicRequestId,
                    errorCode,
                    exception
            );
        }
    }
}
