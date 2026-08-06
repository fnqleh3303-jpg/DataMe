package com.b204.datame.public_chat.service;

import com.b204.datame.public_chat.domain.PublicChatStatus;
import com.b204.datame.public_chat.dto.res.PublicChatListItemResponseDto;
import com.b204.datame.public_chat.dto.res.PublicChatMessageResponseDto;
import com.b204.datame.public_chat.repository.PublicChatMessageRepository;
import com.b204.datame.public_chat.repository.PublicChatRepository;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PublicChatQueryService {

    private final PublicChatRepository publicChatRepository;
    private final PublicChatMessageRepository publicChatMessageRepository;

    /** 해당 페르소나 주인의 승인된 공개 대화를 최신순으로 반환한다. */
    @Transactional(readOnly = true)
    public List<PublicChatListItemResponseDto> getApprovedPublicChats(Long personaOwnerId) {
        if (personaOwnerId == null || personaOwnerId <= 0) {
            throw new IllegalArgumentException("userId는 양수여야 합니다.");
        }

        return publicChatRepository
                .findAllByPersonaOwner_UserIdAndStatusOrderByPublicChatIdDesc(
                        personaOwnerId,
                        PublicChatStatus.APPROVED
                )
                .stream()
                .map(PublicChatListItemResponseDto::from)
                .toList();
    }

    /** 해당 사용자 소유의 승인된 공개 대화 메시지를 원본 순서대로 반환한다. */
    @Transactional(readOnly = true)
    public List<PublicChatMessageResponseDto> getApprovedPublicChatMessages(
            Long personaOwnerId,
            Long publicChatId
    ) {
        validatePositiveId(personaOwnerId, "userId");
        validatePositiveId(publicChatId, "publicChatId");

        return publicChatMessageRepository.findPublicMessages(
                        personaOwnerId,
                        publicChatId,
                        PublicChatStatus.APPROVED
                )
                .stream()
                .map(PublicChatMessageResponseDto::from)
                .toList();
    }

    @Transactional
    public void deletePublicChatMessages(Long userId, Long targetId, Long publicChatId) {
        if(!userId.equals(targetId))
            throw new UserException(UserErrorCode.FORBIDDEN);
        publicChatRepository.deleteById(publicChatId);
    }

    private void validatePositiveId(Long value, String field) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
    }

}
