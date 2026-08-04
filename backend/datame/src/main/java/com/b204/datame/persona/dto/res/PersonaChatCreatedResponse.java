package com.b204.datame.persona.dto.res;

import com.b204.datame.persona.domain.PersonaChat;
import io.swagger.v3.oas.annotations.media.Schema;

/** 새 친구 AI 대화가 생성된 결과다. 이 식별자로 PERSONA-006에 첫 질문을 보낸다. */
public record PersonaChatCreatedResponse(
        @Schema(description = "생성된 대화 ID", example = "501")
        Long personaChatId,

        @Schema(description = "대화 목록에 표시할 제목", example = "대학 동기와의 대화")
        String title
) {

    public static PersonaChatCreatedResponse from(PersonaChat personaChat) {
        return new PersonaChatCreatedResponse(
                personaChat.getPersonaChatId(),
                personaChat.getTitle()
        );
    }
}
