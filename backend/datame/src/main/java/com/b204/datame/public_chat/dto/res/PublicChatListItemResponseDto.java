package com.b204.datame.public_chat.dto.res;

import com.b204.datame.public_chat.domain.PublicChatEntity;

public record PublicChatListItemResponseDto(
        Long publicChatId,
        String relationName,
        String visitorName,
        String visitorNickname,
        boolean isAnonymous,
        String title,
        String summary
) {

    public static PublicChatListItemResponseDto from(PublicChatEntity publicChat) {
        return new PublicChatListItemResponseDto(
                publicChat.getPublicChatId(),
                publicChat.getRelationName(),
                publicChat.getVisitorName(),
                publicChat.getVisitorNickname(),
                publicChat.isAnonymous(),
                publicChat.getTitle(),
                publicChat.getSummary()
        );
    }
}
