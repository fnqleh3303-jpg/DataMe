package com.b204.datame.persona.dto.res;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 커서 기반 대화 목록 한 페이지다. PERSONA-003과 PERSONA-004의 응답 형태다.
 *
 * <p>전체 개수를 세지 않는다. 다음 페이지가 있는지만 알면 무한 스크롤을 그릴 수 있고, COUNT 질의는
 * 목록 질의와 같은 비용을 한 번 더 치른다.</p>
 *
 * <p>Spring의 {@code Slice}를 그대로 노출하지 않는다. 내부 페이징 구조가 API 계약이 되면 구현을
 * 바꿀 때 응답이 함께 흔들린다.</p>
 */
public record PersonaChatSliceResponse(
        @Schema(description = "최근 대화부터 정렬된 목록")
        List<PersonaChatSummaryResponse> items,

        @Schema(
                description = "다음 페이지를 요청할 때 cursor로 보낼 값. 다음 페이지가 없으면 null이다.",
                example = "1204"
        )
        Long nextCursor,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        boolean hasNext
) {

    public PersonaChatSliceResponse {
        items = List.copyOf(items);
    }

    /**
     * 한 건 더 읽어온 결과를 잘라 한 페이지로 만든다.
     *
     * <p>호출하는 쪽은 {@code size + 1}건을 조회해서 넘긴다. 실제로 더 왔는지로 다음 페이지 유무를
     * 판정하므로 별도 COUNT가 필요 없다.</p>
     *
     * <p>커서는 잘라내고 <em>남긴</em> 마지막 항목의 ID다. 여분으로 읽은 항목의 ID를 쓰면 그 한 건이
     * 다음 페이지에서 빠져 목록에서 영영 사라진다.</p>
     *
     * @param fetched {@code size + 1}건까지 조회한 결과. 최신순으로 정렬돼 있어야 한다
     * @param size    한 페이지에 담을 개수
     */
    public static PersonaChatSliceResponse of(List<PersonaChatSummaryResponse> fetched, int size) {
        boolean hasNext = fetched.size() > size;
        List<PersonaChatSummaryResponse> items = hasNext
                ? List.copyOf(fetched.subList(0, size))
                : List.copyOf(fetched);

        // 다음 페이지가 없으면 커서를 비운다. 마지막 항목의 ID를 남기면 FE가 빈 페이지를 한 번 더 부른다.
        Long nextCursor = hasNext ? items.getLast().personaChatId() : null;
        return new PersonaChatSliceResponse(items, nextCursor, hasNext);
    }
}
