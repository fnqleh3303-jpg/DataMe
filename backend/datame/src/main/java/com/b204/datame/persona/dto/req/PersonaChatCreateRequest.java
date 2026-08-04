package com.b204.datame.persona.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 친구 AI 대화 생성 요청이다.
 *
 * <p>질문은 포함하지 않는다. 대화를 만든 뒤 PERSONA-006으로 첫 질문을 보낸다.</p>
 */
public record PersonaChatCreateRequest(
        @Schema(description = "대화할 상대(페르소나 주인)의 사용자 ID", example = "77")
        @NotNull(message = "ownerId는 필수 입력 값입니다.")
        @Positive(message = "ownerId는 양수여야 합니다.")
        Long ownerId,

        @Schema(
                description = "상대와의 관계 설명. 자연어를 그대로 저장하며 AI 프롬프트에서 데이터로 격리한다.",
                example = "대학 동기"
        )
        @NotBlank(message = "관계 설명은 필수 입력 값입니다.")
        @Size(max = 100, message = "관계 설명은 100자를 넘을 수 없습니다.")
        String relationName,

        @Schema(
                description = "프리셋에서 고른 관계가 아니라 직접 입력한 자연어인지 여부. "
                        + "생략하면 직접 입력으로 본다.",
                example = "true"
        )
        Boolean isCustom,

        @Schema(description = "익명으로 대화할지 여부", example = "true")
        @NotNull(message = "isAnonymous는 필수 입력 값입니다.")
        Boolean isAnonymous
) {
}
