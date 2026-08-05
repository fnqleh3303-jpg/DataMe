package com.b204.datame.public_chat.dto.res;

import com.b204.datame.public_chat.domain.PublicChatMessageEntity;

public record PublicChatMessageResponseDto(
        int sequence,
        String role,
        String content,
        long originalCreatedAt
) {

    public static PublicChatMessageResponseDto from(PublicChatMessageEntity message) {
        return new PublicChatMessageResponseDto(
                message.getSequence(),
                message.getRole().wireValue(),
                message.getContent(),
                message.getOriginalCreatedAt()
        );
    }
}
