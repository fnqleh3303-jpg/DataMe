package com.b204.datame.persona.dto.res;

import com.b204.datame.persona.domain.PersonaChat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 대화 목록에 한 줄로 보이는 대화 한 건이다. PERSONA-003과 PERSONA-004가 같은 형태를 쓴다.
 *
 * <p>메시지 미리보기와 마지막 대화 시각은 담지 않는다. 대화 메타는 MySQL에 있고 메시지는 Redis
 * STREAM에 있어서, 목록에 미리보기를 넣으면 대화 수만큼 Redis 조회가 따라붙는다. 명세서도 목록에는
 * 제목만 요구한다. 나와의 AI 목록이 미리보기를 주는 것은 그쪽 메타와 메시지가 모두 Redis에 있어
 * 추가 비용이 없기 때문이지, 같은 화면 요구사항이라서가 아니다.</p>
 */
public record PersonaChatSummaryResponse(
        @Schema(description = "대화 ID. 상세 조회와 커서에 사용한다.", example = "1204")
        Long personaChatId,

        @Schema(description = "대화 목록에 표시할 제목", example = "대학 동기와의 대화")
        String title,

        @Schema(description = "방문자가 입력한 관계 설명 원문", example = "대학 동기")
        String relationName,

        @Schema(description = "방문자가 익명으로 시작한 대화인지 여부", example = "true")
        boolean isAnonymous,

        @Schema(description = "대화 상대. 내가 받은 대화면 방문자, 내가 보낸 대화면 주인이다.")
        PersonaChatPartnerResponse partner,

        @Schema(description = "대화가 생성된 시각", example = "2026-08-05T14:02:11")
        LocalDateTime createdAt
) {

    /**
     * 대화 한 건을 목록 항목으로 바꾼다.
     *
     * <p>상대방은 이미 만들어진 값을 받는다. 어느 쪽이 상대인지와 익명을 가릴지는 조회 방향에
     * 달려 있어 서비스가 정한다.</p>
     */
    public static PersonaChatSummaryResponse of(
            PersonaChat personaChat,
            PersonaChatPartnerResponse partner
    ) {
        return new PersonaChatSummaryResponse(
                personaChat.getPersonaChatId(),
                personaChat.getTitle(),
                personaChat.getRelationName(),
                personaChat.isAnonymous(),
                partner,
                personaChat.getCreatedAt()
        );
    }
}
