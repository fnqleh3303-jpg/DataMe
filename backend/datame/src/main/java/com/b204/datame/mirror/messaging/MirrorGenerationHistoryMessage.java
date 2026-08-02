package com.b204.datame.mirror.messaging;

import com.b204.datame.mirror.domain.MirrorChatMessage;

/** Redis 내부 식별자를 제외하고 FastAPI에 전달하는 간결한 이전 대화 메시지다. */
public record MirrorGenerationHistoryMessage(
        String role,
        String content
) {

    public MirrorGenerationHistoryMessage {
        if (!"user".equals(role) && !"ai".equals(role)) {
            throw new IllegalArgumentException("history role must be user or ai.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("history content is required.");
        }
    }

    public static MirrorGenerationHistoryMessage from(MirrorChatMessage message) {
        if (message == null) {
            throw new IllegalArgumentException("history message is required.");
        }
        return new MirrorGenerationHistoryMessage(message.role().wireValue(), message.content());
    }
}
