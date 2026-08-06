package com.b204.datame.persona.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.persona.dto.req.PersonaChatCreateRequest;
import com.b204.datame.persona.dto.req.PersonaChatQuestionRequest;
import com.b204.datame.persona.dto.res.PersonaChatCreatedResponse;
import com.b204.datame.persona.service.PersonaChatCommandService;
import com.b204.datame.persona.service.PersonaChatMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/persona-chats")
@RequiredArgsConstructor
@Tag(
        name = "친구 AI 대화",
        description = "다른 사용자의 프로필과 말투를 학습한 AI와 대화하는 API"
)
public class PersonaChatCommandController {

    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    // nginx가 앞단에 있어 이 헤더를 끄지 않으면 토큰이 모여서 한 번에 나간다. FastAPI도 같은 헤더를 쓴다.
    private static final String ACCEL_BUFFERING_HEADER = "X-Accel-Buffering";
    private static final String ACCEL_BUFFERING_OFF = "no";

    private final PersonaChatCommandService personaChatCommandService;
    private final PersonaChatMessageService personaChatMessageService;

    /** 방문자와 프로필 주인 사이의 새 대화를 만든다. 질문은 PERSONA-006으로 따로 보낸다. */
    @Operation(
            summary = "친구 AI 대화 생성",
            description = "상대와의 관계를 자연어로 입력해 대화를 만듭니다. 관계 설명은 저장되어 "
                    + "AI 프롬프트에 데이터로 전달됩니다. 상대가 공개한 프로필이 없으면 대화를 "
                    + "만들 수 없습니다. 생성 후 반환된 personaChatId로 질문을 전송합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "대화 생성 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "관계 설명 형식 오류, 또는 자신을 대상으로 요청",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "상대가 공개한 프로필이 없음",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "대상 사용자를 찾을 수 없음",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "422",
                    description = "상대의 분석이 완료되지 않아 참고할 프로필이 없음",
                    content = @io.swagger.v3.oas.annotations.media.Content
            )
    })
    @PostMapping
    public ResponseEntity<ApiResponse<PersonaChatCreatedResponse>> createChat(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @Valid @RequestBody PersonaChatCreateRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                personaChatCommandService.createChat(principal.getUserId(), request)
        ));
    }

    /** 기존 대화에 질문을 저장하고 친구 AI 답변을 SSE로 중계한다. */
    @Operation(
            summary = "친구 AI에 메시지 전송",
            description = "방문자 메시지를 저장하고 상대의 프로필·말투와 이전 대화를 바탕으로 만든 "
                    + "AI 답변을 SSE로 스트리밍합니다. 첫 이벤트는 저장된 메시지 ID를 담은 accepted이며, "
                    + "이어서 token이 반복되고 마지막에 done 또는 error가 옵니다. "
                    + "상대의 공개 설정은 메시지를 보낼 때마다 다시 확인합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "AI 답변 스트림 시작"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "질문 형식 오류, 또는 Idempotency-Key 누락·형식 오류",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "403",
                    description = "상대가 공개를 내려 더 이상 대화할 수 없음",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "대화를 찾을 수 없거나 내가 시작한 대화가 아님",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409",
                    description = "이미 접수된 질문이거나 같은 대화의 답변을 생성 중",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "422",
                    description = "상대의 분석이 완료되지 않아 참고할 프로필이 없음",
                    content = @io.swagger.v3.oas.annotations.media.Content
            )
    })
    @PostMapping(value = "/{personaChatId}/messages")
    public ResponseEntity<SseEmitter> sendMessage(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @PathVariable long personaChatId,

            // 런타임에는 required=false로 받아 누락도 공통 ApiResponse 형식의 400으로 변환한다.
            @Parameter(
                    description = "중복 요청을 방지하는 UUID. 같은 요청을 재시도할 때는 같은 값을 사용합니다. "
                            + "생성이 실패한 뒤 다시 질문할 때는 새 값을 사용합니다.",
                    required = true
            )
            @RequestHeader(value = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey,

            @Valid @RequestBody PersonaChatQuestionRequest request
    ) {
        SseEmitter emitter = personaChatMessageService.sendMessage(
                principal.getUserId(),
                personaChatId,
                idempotencyKey,
                request.question()
        );

        // 프록시 버퍼링을 끄지 않으면 토큰이 모였다가 한 번에 나가 스트리밍 효과가 사라진다.
        // 프록시 버퍼링을 끄지 않으면 토큰이 모였다가 한 번에 나가 스트리밍 효과가 사라진다.
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .cacheControl(CacheControl.noCache())
                .header(ACCEL_BUFFERING_HEADER, ACCEL_BUFFERING_OFF)
                .body(emitter);
    }
}

