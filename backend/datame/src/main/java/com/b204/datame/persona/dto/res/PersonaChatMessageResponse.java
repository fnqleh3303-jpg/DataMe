package com.b204.datame.persona.dto.res;

import com.b204.datame.persona.domain.PersonaChatMessage;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 대화 상세에 실리는 메시지 한 건이다.
 *
 * <p>{@code role}은 enum 이름이 아니라 저장값({@code user} · {@code ai})을 그대로 내보낸다. Redis에
 * 쌓인 값이면서 AI 요청의 {@code history[].role}에 쓰이는 값이라, 여기서만 다른 표기를 쓰면 FE가
 * SSE 이벤트와 상세 조회 응답을 서로 다른 규칙으로 다뤄야 한다.</p>
 *
 * <p>{@code createdAt}은 epoch milliseconds다. 대화 메타의 생성 시각이 ISO-8601 문자열인 것과
 * 다르다. 메시지는 Redis STREAM에 숫자로 쌓이고 대화는 MySQL {@code DATETIME}에 있어서 생기는
 * 차이이며, 한쪽에 맞추려고 변환하지 않는다.</p>
 */
public record PersonaChatMessageResponse(
        @Schema(description = "메시지 ID. 방문자 메시지 ID는 진행 중인 응답 식별에도 쓰인다.", example = "9101")
        long messageId,

        @Schema(description = "메시지를 보낸 쪽", example = "user", allowableValues = {"user", "ai"})
        String role,

        @Schema(description = "메시지 본문", example = "너 매운 거 좋아했었나?")
        String content,

        @Schema(description = "저장 시각 (epoch milliseconds)", example = "1754369731000")
        long createdAt
) {

    /**
     * Redis에서 읽은 메시지를 응답으로 바꾼다.
     *
     * <p>{@code personaChatId}는 싣지 않는다. 상세 응답이 이미 대화 하나로 묶여 있어 메시지마다
     * 같은 값을 반복할 이유가 없다.</p>
     */
    public static PersonaChatMessageResponse from(PersonaChatMessage message) {
        return new PersonaChatMessageResponse(
                message.messageId(),
                message.role().wireValue(),
                message.content(),
                message.createdAt()
        );
    }
}
