package com.b204.datame.persona.dto.res;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 질문 접수를 알리는 SSE {@code accepted} 이벤트의 본문이다.
 *
 * <p>토큰보다 먼저 나가는 첫 이벤트다. 방문자 메시지가 Redis에 저장되었고 응답 생성이 시작됐다는
 * 뜻이며, FE는 이 ID로 낙관적으로 렌더링한 질문을 실제 메시지에 붙인다.</p>
 *
 * <p>{@code personaChatId}를 함께 담는다. 경로 변수로 이미 알고 있는 값이지만, FE가 여러 대화를
 * 동시에 열어둔 상태에서 어느 스트림의 이벤트인지 본문만 보고 구분할 수 있게 한다.</p>
 */
public record PersonaMessageAcceptedResponse(
        @Schema(description = "질문을 보낸 대화 ID", example = "501")
        Long personaChatId,

        @Schema(description = "저장된 방문자 메시지 ID", example = "9101")
        Long userMessageId
) {
}
