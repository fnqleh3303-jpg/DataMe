package com.b204.datame.public_request.service;

import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.persona.domain.PersonaChatMessage;
import com.b204.datame.persona.repository.PersonaChatRedisRepository;
import com.b204.datame.persona.repository.PersonaChatRepository;
import com.b204.datame.public_chat.domain.PublicChatEntity;
import com.b204.datame.public_chat.event.PublicChatSummaryRequestedEvent;
import com.b204.datame.public_chat.repository.PublicChatRepository;
import com.b204.datame.public_request.exception.PublicRequestErrorCode;
import com.b204.datame.public_request.exception.PublicRequestException;
import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.public_request.domain.PublicRequestStatus;
import com.b204.datame.public_request.dto.req.PublicRequestCreateRequestDto;
import com.b204.datame.public_request.dto.res.PublicRequestInfoResponseDto;
import com.b204.datame.public_request.event.PublicRequestNotificationEvent;
import com.b204.datame.public_request.repository.PublicRequestRepository;
import com.b204.datame.user.domain.UserEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PublicRequestService {
    private final PublicRequestRepository publicRequestRepository;
    private final PersonaChatRepository personaChatRepository;
    private final PersonaChatRedisRepository personaChatRedisRepository;
    private final PublicChatRepository publicChatRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public PublicRequestInfoResponseDto createPublicRequest(
            Long requesterId,
            Long chatId,
            PublicRequestCreateRequestDto request
    ) {
        PersonaChat personaChat = personaChatRepository
                .findByParticipant(chatId, requesterId)
                .orElseThrow(() -> new PublicRequestException(PublicRequestErrorCode.CHAT_NOT_FOUND));

        if (personaChat.getVisitor() == null) {
            throw new PublicRequestException(PublicRequestErrorCode.CHAT_PARTICIPANT_WITHDRAWN);
        }

        UserEntity requester = resolveRequester(personaChat, requesterId);
        UserEntity approver = resolveApprover(personaChat, requesterId);
        if (personaChat.isAnonymous() && !request.isAnonymous()) {
            throw new PublicRequestException(PublicRequestErrorCode.ANONYMITY_REQUIRED);
        }
        List<PersonaChatMessage> messages = findMessageRange(
                chatId,
                request.startMessageId(),
                request.endMessageId()
        );

        PublicChatEntity publicChat = createPublicChat(
                personaChat,
                request.isAnonymous(),
                messages
        );
        PublicChatEntity savedPublicChat = publicChatRepository.save(publicChat);

        PublicRequestEntity publicRequest = PublicRequestEntity.create(
                personaChat,
                savedPublicChat,
                requester,
                approver,
                request.scopeType(),
                request.isAnonymous(),
                request.startMessageId(),
                request.endMessageId()
        );
        PublicRequestEntity savedPublicRequest = publicRequestRepository.save(publicRequest);
        publishNotificationEvent(savedPublicRequest, requester, approver);
        return PublicRequestInfoResponseDto.from(savedPublicRequest);
    }

    @Transactional(readOnly = true)
    public List<PublicRequestInfoResponseDto> getSentPublicRequests(Long userId) {
        return publicRequestRepository.findByRequester_UserId(userId)
                .stream().map(PublicRequestInfoResponseDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicRequestInfoResponseDto> getReceivedPublicRequests(Long userId) {
        return publicRequestRepository.findByApprover_UserId(userId)
                .stream().map(PublicRequestInfoResponseDto::from)
                .toList();
    }

    @Transactional
    public PublicRequestInfoResponseDto approvePublicRequest(
            Long approverId,
            long requestId
    ) {
        PublicRequestEntity publicRequest = findRequestForResponse(requestId, approverId);
        publicRequest.getPublicChat().startSummaryGeneration();
        publicRequest.approve();
        PublicRequestInfoResponseDto response = PublicRequestInfoResponseDto.from(publicRequest);
        publishNotificationEvent(publicRequest, publicRequest.getApprover(), publicRequest.getRequester());
        eventPublisher.publishEvent(new PublicChatSummaryRequestedEvent(
                publicRequest.getPublicRequestId()
        ));
        return response;
    }

    @Transactional
    public PublicRequestInfoResponseDto rejectPublicRequest(Long approverId, long requestId) {
        PublicRequestEntity publicRequest = findRequestForResponse(requestId, approverId);
        publicRequest.reject();
        PublicRequestInfoResponseDto response = PublicRequestInfoResponseDto.from(publicRequest);
        publishNotificationEvent(publicRequest, publicRequest.getApprover(), publicRequest.getRequester());
        PublicChatEntity rejectedPublicChat = publicRequest.detachRejectedPublicChat();
        publicRequestRepository.flush();
        publicChatRepository.delete(rejectedPublicChat);
        return response;
    }

    @Transactional
    public void cancelPublicRequest(Long requesterId, long requestId) {
        PublicRequestEntity publicRequest = findRequestByIdForUpdate(requestId);
        if (!publicRequest.getRequester().getUserId().equals(requesterId)) {
            throw new PublicRequestException(PublicRequestErrorCode.NOT_REQUEST_REQUESTER);
        }
        if (publicRequest.getStatus() != PublicRequestStatus.PENDING) {
            throw new PublicRequestException(PublicRequestErrorCode.ALREADY_RESPONED_REQUEST);
        }
        deleteRequestAndPublicChat(publicRequest);
    }

    private PublicRequestEntity findRequestForResponse(long requestId, Long approverId) {
        PublicRequestEntity publicRequest = findRequestByIdForUpdate(requestId);
        if (!publicRequest.getApprover().getUserId().equals(approverId)) {
            throw new PublicRequestException(PublicRequestErrorCode.NOT_REQUEST_APPROVER);
        }
        if (publicRequest.getStatus() != PublicRequestStatus.PENDING) {
            throw new PublicRequestException(PublicRequestErrorCode.ALREADY_RESPONED_REQUEST);
        }
        return publicRequest;
    }

    private PublicRequestEntity findRequestByIdForUpdate(long requestId) {
        if (requestId <= 0) {
            throw new PublicRequestException(PublicRequestErrorCode.REQUEST_NOT_FOUND);
        }

        return publicRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new PublicRequestException(PublicRequestErrorCode.REQUEST_NOT_FOUND));
    }

    private void publishNotificationEvent(
            PublicRequestEntity publicRequest,
            UserEntity actor,
            UserEntity recipient
    ) {
        boolean isAnonymousVisitor = publicRequest.isAnonymous()
                && (publicRequest.getPersonaChat().getVisitor() != null
                && publicRequest.getPersonaChat().getVisitor().getUserId().equals(actor.getUserId()));

        eventPublisher.publishEvent(new PublicRequestNotificationEvent(
                publicRequest.getPublicRequestId(),
                publicRequest.getPersonaChat().getPersonaChatId(),
                actor.getUserId(),
                recipient.getUserId(),
                actor.getName(),
                isAnonymousVisitor,
                publicRequest.getStatus()
        ));
    }

    private UserEntity resolveRequester(PersonaChat personaChat, Long requesterId) {
        return personaChat.getOwnerId().equals(requesterId)
                ? personaChat.getOwner()
                : personaChat.getVisitor() != null ? personaChat.getVisitor() : null;
    }

    private UserEntity resolveApprover(PersonaChat personaChat, Long requesterId) {
        UserEntity expectedApprover = personaChat.getOwnerId().equals(requesterId)
                ? personaChat.getVisitor() != null ? personaChat.getVisitor() : null
                : personaChat.getOwner();

        return expectedApprover;
    }

    private List<PersonaChatMessage> findMessageRange(
            Long chatId,
            Long startMessageId,
            Long endMessageId
    ) {
        try {
            List<PersonaChatMessage> messages = personaChatRedisRepository.findMessageRange(
                    chatId,
                    startMessageId,
                    endMessageId
            );
            if (messages.isEmpty()) {
                throw new PublicRequestException(PublicRequestErrorCode.INVALID_MESSAGE_RANGE);
            }
            return messages;
        } catch (DataAccessException exception) {
            throw new PublicRequestException(PublicRequestErrorCode.MESSAGE_STORE_UNAVAILABLE);
        }
    }

    private PublicChatEntity createPublicChat(
            PersonaChat personaChat,
            boolean isAnonymous,
            List<PersonaChatMessage> messages
    ) {
        PublicChatEntity publicChat = PublicChatEntity.pending(
                personaChat.getOwner(),
                personaChat.getVisitor() != null ? personaChat.getVisitor() : null,
                personaChat.getRelationName(),
                isAnonymous
        );

        for (int sequence = 0; sequence < messages.size(); sequence++) {
            PersonaChatMessage message = messages.get(sequence);
            publicChat.addMessage(
                    message.messageId(),
                    sequence,
                    message.role(),
                    message.content(),
                    message.createdAt()
            );
        }
        return publicChat;
    }

    /** 요청 FK를 먼저 제거한 뒤 공개 대화와 cascade 대상 메시지를 삭제한다. */
    private void deleteRequestAndPublicChat(PublicRequestEntity publicRequest) {
        PublicChatEntity publicChat = publicRequest.getPublicChat();
        publicRequestRepository.delete(publicRequest);
        publicRequestRepository.flush();
        publicChatRepository.delete(publicChat);
    }

}
