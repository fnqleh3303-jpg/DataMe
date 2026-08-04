package com.b204.datame.mirror.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.mirror.dto.req.MirrorChatQuestionRequest;
import com.b204.datame.mirror.service.MirrorChatCommandService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/mirror-chats")
@RequiredArgsConstructor
@Tag(
        name = "나와의 AI 채팅",
        description = "사용자 프로필과 이전 대화를 바탕으로 나를 닮은 AI와 대화하는 API"
)
public class MirrorChatCommandController {

    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    // nginx가 앞단에 있어 이 헤더를 끄지 않으면 토큰이 모여서 한 번에 나간다. FastAPI도 같은 헤더를 쓴다.
    private static final String ACCEL_BUFFERING_HEADER = "X-Accel-Buffering";
    private static final String ACCEL_BUFFERING_OFF = "no";

    private final MirrorChatCommandService mirrorChatCommandService;

    /** 새 대화와 최초 질문을 저장하고 AI 답변을 SSE로 중계한다. */
    @Operation(
            summary = "새 대화 생성 및 최초 질문 전송",
            description = "대화와 최초 사용자 메시지를 저장한 뒤 AI 답변을 SSE로 스트리밍합니다. "
                    + "첫 이벤트는 새 대화 식별자를 담은 accepted이며, 이어서 token이 반복되고 "
                    + "마지막에 done 또는 error가 옵니다."
    )
    @ApiResponses(
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "AI 답변 스트림 시작"
            )
    )
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> createChat(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            // 런타임에는 required=false로 받아 누락도 공통 ApiResponse 형식의 400으로 변환한다.
            @Parameter(
                    description = "중복 요청을 방지하는 UUID. 같은 요청을 재시도할 때는 같은 값을 사용합니다.",
                    required = true
            )
            @RequestHeader(value = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey,

            @Valid @RequestBody MirrorChatQuestionRequest request
    ) {
        return streamResponse(mirrorChatCommandService.createChat(
                principal.getUserId(),
                idempotencyKey,
                request.question()
        ));
    }

    /** 기존 대화에 질문을 저장하고 AI 답변을 SSE로 중계한다. */
    @Operation(
            summary = "기존 대화에 질문 전송",
            description = "기존 대화에 사용자 메시지를 저장하고 이전 대화와 프로필을 바탕으로 만든 "
                    + "AI 답변을 SSE로 스트리밍합니다. 첫 이벤트는 accepted이며 이어서 token, "
                    + "마지막에 done 또는 error가 옵니다."
    )
    @ApiResponses(
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "AI 답변 스트림 시작"
            )
    )
    @PostMapping(value = "/{mirrorChatId}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> sendMessage(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @PathVariable long mirrorChatId,

            // 런타임에는 required=false로 받아 누락도 공통 ApiResponse 형식의 400으로 변환한다.
            @Parameter(
                    description = "중복 요청을 방지하는 UUID. 같은 요청을 재시도할 때는 같은 값을 사용합니다.",
                    required = true
            )
            @RequestHeader(value = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey,

            @Valid @RequestBody MirrorChatQuestionRequest request
    ) {
        return streamResponse(mirrorChatCommandService.sendMessage(
                principal.getUserId(),
                mirrorChatId,
                idempotencyKey,
                request.question()
        ));
    }

    /** 프록시 버퍼링을 끄고 SSE 응답 헤더를 붙인다. */
    private ResponseEntity<SseEmitter> streamResponse(SseEmitter emitter) {
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .cacheControl(CacheControl.noCache())
                .header(ACCEL_BUFFERING_HEADER, ACCEL_BUFFERING_OFF)
                .body(emitter);
    }

    /** 인증 사용자가 소유한 대화와 관련 Redis 데이터를 즉시 삭제한다. */
    @Operation(
            summary = "이전 대화 삭제",
            description = "선택한 대화와 메시지를 영구 삭제합니다. 삭제한 대화는 복구할 수 없습니다."
    )
    @ApiResponses(
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "대화 삭제 완료"
            )
    )
    @DeleteMapping("/{mirrorChatId}")
    public ResponseEntity<ApiResponse<Void>> deleteChat(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @PathVariable long mirrorChatId
    ) {
        mirrorChatCommandService.deleteChat(principal.getUserId(), mirrorChatId);
        return ResponseEntity.ok(ApiResponse.success("대화가 삭제되었습니다."));
    }
}
