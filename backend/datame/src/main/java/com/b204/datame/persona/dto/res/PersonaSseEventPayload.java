package com.b204.datame.persona.dto.res;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 방문자에게 내보내는 SSE data payload다.
 *
 * <p>이벤트 이름(token·done·error)으로 종류를 구분하고, 해당 이벤트에 없는 필드는 직렬화하지
 * 않는다. FastAPI가 done에 함께 주는 usage는 방문자 계약에 포함하지 않는다.</p>
 *
 * <p>BE가 FastAPI에서 받는 형식(본문의 {@code type}으로 구분)과 다르다. FE는 EventSource의
 * 이벤트 이름으로 분기하므로 중계하면서 형식을 바꾼다.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "친구 AI 응답 스트림의 이벤트 본문")
public record PersonaSseEventPayload(
        @Schema(description = "token 이벤트의 글자 조각", example = "아")
        String delta,

        @Schema(description = "done 이벤트의 답변 전문", example = "아 나 매운 거 진짜 못 먹어 ㅋㅋ")
        String content,

        @Schema(description = "done 이벤트에서 저장된 AI 메시지 ID", example = "9102")
        Long messageId,

        @Schema(description = "error 이벤트의 실패 원인 코드", example = "LLM_FAILED")
        String errorCode,

        @Schema(description = "error 이벤트의 사용자 표시 문구", example = "AI 응답 생성에 실패했습니다")
        String errorMessage,

        @Schema(description = "이벤트 생성 시각(epoch milli)", example = "1754268000000")
        long createdAt
) {

    public static PersonaSseEventPayload token(String delta, long createdAt) {
        return new PersonaSseEventPayload(delta, null, null, null, null, createdAt);
    }

    /**
     * 답변 전문과 저장된 메시지 ID를 함께 알린다.
     *
     * <p>{@code messageId}는 저장이 확정한 값이다. 임대를 잃어 답변을 저장하지 못한 경우에는
     * 이 이벤트를 보내지 않는다.</p>
     */
    public static PersonaSseEventPayload done(String content, long messageId, long createdAt) {
        return new PersonaSseEventPayload(null, content, messageId, null, null, createdAt);
    }

    public static PersonaSseEventPayload error(String errorCode, String errorMessage, long createdAt) {
        return new PersonaSseEventPayload(null, null, null, errorCode, errorMessage, createdAt);
    }
}
