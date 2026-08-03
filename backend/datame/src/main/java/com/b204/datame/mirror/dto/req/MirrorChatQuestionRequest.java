package com.b204.datame.mirror.dto.req;

import jakarta.validation.constraints.NotBlank;

/** 나와의 AI에 전달할 사용자 질문 요청이다. */
public record MirrorChatQuestionRequest(
        @NotBlank(message = "질문은 필수 입력 값입니다.")
        String question
) {
}
