package com.b204.datame.persona.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.persona.dto.req.PersonaChatCreateRequest;
import com.b204.datame.persona.dto.res.PersonaChatCreatedResponse;
import com.b204.datame.persona.service.PersonaChatCommandService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/persona-chats")
@RequiredArgsConstructor
@Tag(
        name = "친구 AI 대화",
        description = "다른 사용자의 프로필과 말투를 학습한 AI와 대화하는 API"
)
public class PersonaChatCommandController {

    private final PersonaChatCommandService personaChatCommandService;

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
}
