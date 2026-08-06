package com.b204.datame.public_chat.service;

import com.b204.datame.public_chat.ai.PublicChatSummaryResponse;
import com.b204.datame.public_chat.domain.PublicChatEntity;
import com.b204.datame.public_chat.domain.PublicChatStatus;
import com.b204.datame.public_chat.domain.PublicChatSummaryFailureCode;
import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.public_request.domain.PublicRequestStatus;
import com.b204.datame.public_request.repository.PublicRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PublicChatSummaryResultService {
    private final PublicRequestRepository publicRequestRepository;

    @Transactional
    public void complete(long publicRequestId, PublicChatSummaryResponse response) {
        PublicRequestEntity publicRequest = publicRequestRepository.findByIdForUpdate(publicRequestId)
                .orElseThrow(() -> new IllegalStateException("공개 요청을 찾을 수 없습니다."));
        PublicChatEntity publicChat = publicRequest.getPublicChat();

        if (response.publicRequestId() != publicRequestId) {
            throw new IllegalArgumentException("AI 응답의 publicRequestId가 요청과 일치하지 않습니다.");
        }
        if (publicRequest.getStatus() != PublicRequestStatus.APPROVED
                || publicChat == null
                || publicChat.getStatus() != PublicChatStatus.PROCESSING) {
            log.info(
                    "완료된 공개 대화 요약 결과를 건너뜁니다. requestId={}, requestStatus={}, chatStatus={}",
                    publicRequestId,
                    publicRequest.getStatus(),
                    publicChat == null ? null : publicChat.getStatus()
            );
            return;
        }

        publicChat.approve(response.title(), response.summary());
    }

    @Transactional
    public void fail(long publicRequestId, PublicChatSummaryFailureCode errorCode) {
        publicRequestRepository.findByIdForUpdate(publicRequestId).ifPresentOrElse(publicRequest -> {
            PublicChatEntity publicChat = publicRequest.getPublicChat();
            if (publicRequest.getStatus() == PublicRequestStatus.APPROVED
                    && publicChat != null
                    && publicChat.getStatus() == PublicChatStatus.PROCESSING) {
                publicChat.failSummaryGeneration(errorCode);
            }
        }, () -> log.error("실패 처리할 공개 요청을 찾을 수 없습니다. requestId={}", publicRequestId));
    }
}
