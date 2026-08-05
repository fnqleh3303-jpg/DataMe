package com.b204.datame.public_request.service;

import com.b204.datame.notification.domain.NotificationType;
import com.b204.datame.notification.service.NotificationCommandService;
import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.persona.repository.PersonaChatRedisRepository;
import com.b204.datame.persona.repository.PersonaChatRepository;
import com.b204.datame.public_request.Exception.PublicRequestErrorCode;
import com.b204.datame.public_request.Exception.PublicRequestException;
import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.public_request.domain.PublicRequestStatus;
import com.b204.datame.public_request.dto.req.PublicRequestCreateRequestDto;
import com.b204.datame.public_request.dto.res.PublicRequestInfoResponseDto;
import com.b204.datame.public_request.repository.PublicRequestRepository;
import com.b204.datame.user.domain.UserEntity;
import lombok.RequiredArgsConstructor;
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
    private final NotificationCommandService notificationCommandService;

    @Transactional
    public PublicRequestInfoResponseDto createPublicRequest(
            Long requesterId,
            Long chatId,
            PublicRequestCreateRequestDto request
    ) {
        PersonaChat personaChat = personaChatRepository
                .findByParticipant(chatId, requesterId)
                .orElseThrow(() -> new PublicRequestException(PublicRequestErrorCode.CHAT_NOT_FOUND));

        UserEntity requester = resolveRequester(personaChat, requesterId);
        UserEntity approver = resolveApprover(personaChat, requesterId, request.approverId());
        if (personaChat.isAnonymous() && !request.isAnonymous()) {
            throw new PublicRequestException(PublicRequestErrorCode.ANONYMITY_REQUIRED);
        }
        validateMessageRange(chatId, request.startMessageId(), request.endMessageId());

        PublicRequestEntity publicRequest = PublicRequestEntity.create(
                personaChat,
                requester,
                approver,
                request.scopeType(),
                request.isAnonymous(),
                request.startMessageId(),
                request.endMessageId()
        );
        notificationCommandService.createIfEnabled(
                approver.getUserId(),
                NotificationType.PUBLIC_REQUEST_PENDING,
                createNotificationTitle(publicRequest, requester, "요청"),
                "공개 대화를 요청했습니다.",
                "/share-requests"
        );
        return PublicRequestInfoResponseDto.from(publicRequestRepository.save(publicRequest));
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
    public PublicRequestInfoResponseDto approvePublicRequest(Long approverId, long requestId) {
        PublicRequestEntity publicRequest = findRequestForResponse(requestId, approverId);
        publicRequest.approve();
        notificationCommandService.createIfEnabled(
                publicRequest.getRequester().getUserId(),
                NotificationType.PUBLIC_REQUEST_APPROVE,
                createNotificationTitle(publicRequest, publicRequest.getApprover(), "승인"),
                "공개 대화를 승인했습니다.",
                "/profile"
        );
        return PublicRequestInfoResponseDto.from(publicRequest);
    }

    @Transactional
    public PublicRequestInfoResponseDto rejectPublicRequest(Long approverId, long requestId) {
        PublicRequestEntity publicRequest = findRequestForResponse(requestId, approverId);
        publicRequest.reject();
        notificationCommandService.createIfEnabled(
                publicRequest.getRequester().getUserId(),
                NotificationType.PUBLIC_REQUEST_REJECT,
                createNotificationTitle(publicRequest, publicRequest.getApprover(), "거절"),
                "공개 대화를 거절했습니다.",
                "/profile"
        );
        return PublicRequestInfoResponseDto.from(publicRequest);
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
        publicRequestRepository.delete(publicRequest);
    }

    private PublicRequestEntity findRequestForResponse(long requestId, Long approverId) {
        PublicRequestEntity publicRequest = findRequestByIdForUpdate(requestId);
        if (!publicRequest.getApprover().getUserId().equals(approverId)) {
            throw new PublicRequestException(PublicRequestErrorCode.NOT_REQUEST_APPROVER);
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

    private String createNotificationTitle(
            PublicRequestEntity publicRequest,
            UserEntity actor,
            String action
    ) {
        boolean isAnonymousVisitor = publicRequest.isAnonymous()
                && publicRequest.getPersonaChat().getVisitorId().equals(actor.getUserId());
        String actorName = isAnonymousVisitor
                ? "누군가(@익명)"
                : String.format("%s(@%s)", actor.getName(), actor.getNickname());
        return String.format("%s님이 공개 대화를 %s했습니다.", actorName, action);
    }

    private UserEntity resolveRequester(PersonaChat personaChat, Long requesterId) {
        return personaChat.getOwnerId().equals(requesterId)
                ? personaChat.getOwner()
                : personaChat.getVisitor();
    }

    private void validateMessageRange(Long chatId, Long startMessageId, Long endMessageId) {
        try {
            boolean exists = personaChatRedisRepository.containsMessageRange(
                    chatId,
                    startMessageId,
                    endMessageId
            );
            if (!exists) {
                throw new PublicRequestException(PublicRequestErrorCode.INVALID_MESSAGE_RANGE);
            }
        } catch (DataAccessException exception) {
            throw new PublicRequestException(PublicRequestErrorCode.MESSAGE_STORE_UNAVAILABLE);
        }
    }

    private UserEntity resolveApprover(PersonaChat personaChat, Long requesterId, Long approverId) {
        UserEntity expectedApprover = personaChat.getOwnerId().equals(requesterId)
                ? personaChat.getVisitor()
                : personaChat.getOwner();

        if (!expectedApprover.getUserId().equals(approverId)) {
            throw new PublicRequestException(PublicRequestErrorCode.INVALID_APPROVER);
        }
        return expectedApprover;
    }

}
