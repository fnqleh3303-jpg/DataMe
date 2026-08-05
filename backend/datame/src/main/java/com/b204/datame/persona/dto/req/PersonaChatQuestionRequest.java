package com.b204.datame.persona.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 친구 AI에 전달할 방문자 질문 요청이다.
 *
 * <p>대화 식별자는 경로 변수로, 재시도 판정 키는 {@code Idempotency-Key} 헤더로 받는다. 본문에는
 * 질문만 담는다.</p>
 *
 * <p>관계 설명과 익명 여부는 여기 없다. 대화를 만들 때(PERSONA-002) 확정해 {@code persona_chat}에
 * 저장했고, 메시지마다 다시 받으면 대화 도중에 관계가 바뀌는 요청을 허용하게 된다.</p>
 */
public record PersonaChatQuestionRequest(
        @Schema(
                description = "친구 AI에 보낼 질문. 공백만 있는 값은 허용하지 않는다.",
                example = "너 매운 거 좋아했었나?"
        )
        @NotBlank(message = "질문은 필수 입력 값입니다.")
        @Size(max = 2_000, message = "질문은 2000자를 넘을 수 없습니다.")
        String question
) {
}
