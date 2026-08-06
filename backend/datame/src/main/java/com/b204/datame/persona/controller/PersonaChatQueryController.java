package com.b204.datame.persona.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.persona.dto.req.PersonaChatListType;
import com.b204.datame.persona.dto.res.PersonaChatDetailResponse;
import com.b204.datame.persona.dto.res.PersonaChatSliceResponse;
import com.b204.datame.persona.service.PersonaChatQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/persona-chats")
@RequiredArgsConstructor
@Tag(
        name = "친구 AI 대화",
        description = "다른 사용자의 프로필과 말투를 학습한 AI와 대화하는 API"
)
public class PersonaChatQueryController {

    private static final String DEFAULT_PAGE_SIZE = "20";
    private static final String DEFAULT_MESSAGE_LIMIT = "100";

    private final PersonaChatQueryService personaChatQueryService;

    /** 내가 받았거나 보낸 대화 목록을 조회한다. PERSONA-003과 PERSONA-004가 이 하나로 갈린다. */
    @Operation(
            summary = "친구 AI 대화 목록 조회",
            description = "type으로 조회 방향을 정합니다. receive는 내가 주인인 대화, send는 내가 방문자인 "
                    + "대화입니다. 최신순이며 cursor에 직전 응답의 nextCursor를 넣어 다음 페이지를 받습니다. "
                    + "메시지 미리보기는 담지 않습니다. 목록에서는 대화 메타만 읽습니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "조회 성공. 결과가 없으면 빈 배열입니다."
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "type 누락·형식 오류, 또는 cursor·size 범위 오류",
                    content = @io.swagger.v3.oas.annotations.media.Content
            )
    })
    @GetMapping
    public ResponseEntity<ApiResponse<PersonaChatSliceResponse>> getChats(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            // 런타임에는 required=false로 받아 누락도 공통 ApiResponse 형식의 400으로 변환한다.
            @Parameter(
                    description = "조회 방향. receive는 내가 받은 대화, send는 내가 보낸 대화입니다.",
                    required = true,
                    schema = @io.swagger.v3.oas.annotations.media.Schema(
                            allowableValues = {"receive", "send"}
                    )
            )
            @RequestParam(required = false) String type,

            @Parameter(description = "직전 응답의 nextCursor. 첫 페이지는 비웁니다.")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "한 페이지 크기 (1~100)")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                personaChatQueryService.getChats(
                        principal.getUserId(),
                        PersonaChatListType.from(type),
                        cursor,
                        size
                )
        ));
    }

    /** 대화 메타와 메시지를 함께 조회한다. 주인과 방문자가 모두 열 수 있다. */
    @Operation(
            summary = "친구 AI 대화 상세 조회",
            description = "대화 메타와 최신 메시지를 함께 반환합니다. 주인과 방문자 모두 조회할 수 있고, "
                    + "질문을 보낼 수 있는 쪽은 viewerRole이 visitor인 경우뿐입니다. "
                    + "activeUserMessageId가 있으면 그 질문의 AI 답변을 생성 중이라 아직 메시지에 없습니다. "
                    + "다만 조회 직후 저장이 끝나면 답변이 함께 실릴 수 있으므로, 해당 질문 뒤에 ai 메시지가 "
                    + "있으면 완료된 것으로 봅니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "대화 ID 또는 limit 범위 오류",
                    content = @io.swagger.v3.oas.annotations.media.Content
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "대화를 찾을 수 없거나 내가 참여한 대화가 아님",
                    content = @io.swagger.v3.oas.annotations.media.Content
            )
    })
    @GetMapping("/{personaChatId}")
    public ResponseEntity<ApiResponse<PersonaChatDetailResponse>> getChat(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @PathVariable long personaChatId,

            @Parameter(description = "최신 메시지부터 가져올 개수 (1~200)")
            @RequestParam(defaultValue = DEFAULT_MESSAGE_LIMIT) int limit
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                personaChatQueryService.getChat(principal.getUserId(), personaChatId, limit)
        ));
    }

    @DeleteMapping("/{personaChatId}")
    public ResponseEntity<ApiResponse<Void>> leftChat(
            @Parameter(hidden = true)
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @PathVariable long personaChatId
    ) {
        personaChatQueryService.leftChat(principal.getUserId(), personaChatId);
        return ResponseEntity.ok(ApiResponse.success("대화방에서 성공적으로 나갔습니다."));
    }
}
