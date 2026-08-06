package com.b204.datame.public_chat.service;

import com.b204.datame.public_chat.ai.PublicChatSummaryException;
import com.b204.datame.public_chat.ai.PublicChatSummaryRequest;
import com.b204.datame.public_chat.domain.PublicChatSummaryFailureCode;
import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.public_request.repository.PublicRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PublicChatSummaryTargetReader {
    private final PublicRequestRepository publicRequestRepository;
    private final PublicChatSummaryRequestFactory requestFactory;

    @Transactional(readOnly = true)
    public PublicChatSummaryRequest read(long publicRequestId) {
        PublicRequestEntity publicRequest = publicRequestRepository.findById(publicRequestId)
                .orElseThrow(() -> new PublicChatSummaryException(
                        PublicChatSummaryFailureCode.INVALID_TARGET,
                        "공개 요청을 찾을 수 없습니다."
                ));
        return requestFactory.create(publicRequest);
    }
}
