package com.b204.datame.public_chat.service;

import com.b204.datame.public_chat.ai.PublicChatSummaryRequest;
import com.b204.datame.public_chat.ai.PublicChatSummaryException;
import com.b204.datame.public_chat.domain.PublicChatEntity;
import com.b204.datame.public_chat.domain.PublicChatMessageEntity;
import com.b204.datame.public_chat.domain.PublicChatStatus;
import com.b204.datame.public_chat.domain.PublicChatSummaryFailureCode;
import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.public_request.domain.PublicRequestStatus;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PublicChatSummaryRequestFactory {

    public PublicChatSummaryRequest create(PublicRequestEntity publicRequest) {
        PublicChatEntity publicChat = publicRequest.getPublicChat();
        if (publicRequest.getStatus() != PublicRequestStatus.APPROVED
                || publicChat == null
                || publicChat.getStatus() != PublicChatStatus.PROCESSING) {
            throw invalidTarget("요약 생성 대상의 상태가 올바르지 않습니다.");
        }

        List<PublicChatMessageEntity> storedMessages = publicChat.getMessages();
        if (storedMessages.isEmpty()) {
            throw invalidTarget("요약할 공개 대화 메시지가 없습니다.");
        }

        int fromIndex = Math.max(0, storedMessages.size() - PublicChatSummaryRequest.MAX_MESSAGES);
        List<PublicChatSummaryRequest.Message> messages = storedMessages
                .subList(fromIndex, storedMessages.size())
                .stream()
                .map(message -> new PublicChatSummaryRequest.Message(
                        message.getRole().wireValue(),
                        message.getContent()
                ))
                .toList();

        return new PublicChatSummaryRequest(
                publicRequest.getPublicRequestId(),
                publicRequest.getPersonaChat().getPersonaChatId(),
                new PublicChatSummaryRequest.Relation(publicChat.getRelationName()),
                new PublicChatSummaryRequest.Visitor(publicRequest.isAnonymous()),
                messages
        );
    }

    private PublicChatSummaryException invalidTarget(String message) {
        return new PublicChatSummaryException(PublicChatSummaryFailureCode.INVALID_TARGET, message);
    }
}
