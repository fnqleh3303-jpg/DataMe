package com.b204.datame.persona.domain;

import java.util.Objects;

/**
 * Redis STREAM 레코드 하나로 저장하는 친구 AI 대화 메시지다.
 *
 * <p>방문자 메시지 ID가 진행 중인 응답 생성도 식별한다. 별도 생성 ID를 두지 않으므로 임대 키와
 * 멱등성 키가 모두 이 ID를 값으로 갖는다.</p>
 *
 * <p>{@code personaChatId}는 MySQL {@code persona_chat}의 식별자다. 이 레코드는 소유권을 담지
 * 않으므로 조회·저장하는 쪽이 방문자 소유 여부를 먼저 확인해야 한다.</p>
 */
public record PersonaChatMessage(
        long messageId,
        long personaChatId,
        PersonaMessageRole role,
        String content,
        long createdAt
) {

    public PersonaChatMessage {
        requirePositive(messageId, "messageId");
        requirePositive(personaChatId, "personaChatId");
        Objects.requireNonNull(role, "role은 필수입니다.");

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("content는 필수입니다.");
        }
        requirePositive(createdAt, "createdAt");
    }

    /** 방문자가 보낸 질문이다. */
    public static PersonaChatMessage user(
            long messageId,
            long personaChatId,
            String content,
            long createdAt
    ) {
        return new PersonaChatMessage(messageId, personaChatId, PersonaMessageRole.USER, content, createdAt);
    }

    /** 스트림이 done으로 끝난 뒤 저장하는 완성된 답변 전문이다. */
    public static PersonaChatMessage ai(
            long messageId,
            long personaChatId,
            String content,
            long createdAt
    ) {
        return new PersonaChatMessage(messageId, personaChatId, PersonaMessageRole.AI, content, createdAt);
    }

    private static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
    }
}
