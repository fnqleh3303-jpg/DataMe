package com.b204.datame.persona.messaging;

import com.b204.datame.persona.domain.PersonaChatMessage;

/**
 * AI 요청 {@code history} 배열의 항목 하나다.
 *
 * <p>Redis 내부 식별자와 시각을 제외하고 계약이 요구하는 두 필드만 남긴다. AI 스키마가
 * {@code additionalProperties: false}이므로 messageId를 함께 보내면 요청 전체가 거부된다.</p>
 */
public record PersonaHistoryMessage(
        String role,
        String content
) {

    public PersonaHistoryMessage {
        // AI 스키마의 enum과 같은 값만 허용한다. 대문자 USER/AI를 보내면 거부된다.
        if (!"user".equals(role) && !"ai".equals(role)) {
            throw new IllegalArgumentException("history role must be user or ai.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("history content is required.");
        }
    }

    public static PersonaHistoryMessage from(PersonaChatMessage message) {
        if (message == null) {
            throw new IllegalArgumentException("history message is required.");
        }
        return new PersonaHistoryMessage(message.role().wireValue(), message.content());
    }
}
