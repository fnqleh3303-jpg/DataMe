package com.b204.datame.persona.dto.res;

import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.persona.domain.PersonaChatViewerRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 대화 메타(MySQL)와 메시지(Redis STREAM)를 합친 상세 응답이다. PERSONA-005의 형태다.
 *
 * <p>주인과 방문자가 모두 열 수 있어서 조회자가 누구냐에 따라 화면이 달라진다. 그 판단에 필요한
 * 값이 {@code viewerRole}과 {@code activeUserMessageId} 둘이다.</p>
 */
public record PersonaChatDetailResponse(
        @Schema(description = "대화 ID", example = "1204")
        Long personaChatId,

        @Schema(description = "대화 제목", example = "대학 동기와의 대화")
        String title,

        @Schema(description = "방문자가 입력한 관계 설명 원문", example = "대학 동기")
        String relationName,

        @Schema(description = "프리셋이 아니라 방문자가 직접 입력한 관계인지 여부", example = "true")
        boolean isCustom,

        @Schema(description = "방문자가 익명으로 시작한 대화인지 여부", example = "true")
        boolean isAnonymous,

        @Schema(
                description = "조회자가 이 대화에서 어느 쪽인지. visitor만 질문을 보낼 수 있다.",
                example = "owner",
                allowableValues = {"owner", "visitor"}
        )
        String viewerRole,

        @Schema(description = "대화 상대. 조회자가 주인이면 방문자, 방문자면 주인이다.")
        PersonaChatPartnerResponse partner,

        @Schema(description = "대화가 생성된 시각", example = "2026-08-05T14:02:11")
        LocalDateTime createdAt,

        @Schema(
                description = "AI 답변을 생성 중인 방문자 메시지 ID. 생성 중이 아니면 null이다.",
                example = "9107"
        )
        Long activeUserMessageId,

        @Schema(description = "시간 오름차순으로 정렬된 메시지")
        List<PersonaChatMessageResponse> messages
) {

    public PersonaChatDetailResponse {
        messages = List.copyOf(messages);
    }

    /**
     * 대화 메타와 Redis에서 읽은 값을 하나의 응답으로 묶는다.
     *
     * <p>{@code activeUserMessageId}가 채워져 있으면 그 메시지에 대한 답변이 아직 저장 전이다. 이때
     * {@code messages}의 마지막은 답변 없는 질문이며, 이는 손상이 아니라 정상이다. 값이 없으면
     * 화면에 대기 표시를 그리지 못해 FE가 답변이 유실된 것으로 오해한다.</p>
     *
     * <p>메시지는 시간 오름차순이어야 한다. Redis는 최신부터 반환하므로 넘기기 전에 뒤집는다.</p>
     */
    public static PersonaChatDetailResponse of(
            PersonaChat personaChat,
            PersonaChatViewerRole viewerRole,
            PersonaChatPartnerResponse partner,
            Long activeUserMessageId,
            List<PersonaChatMessageResponse> messages
    ) {
        return new PersonaChatDetailResponse(
                personaChat.getPersonaChatId(),
                personaChat.getTitle(),
                personaChat.getRelationName(),
                personaChat.isCustom(),
                personaChat.isAnonymous(),
                viewerRole.wireValue(),
                partner,
                personaChat.getCreatedAt(),
                activeUserMessageId,
                messages
        );
    }
}
