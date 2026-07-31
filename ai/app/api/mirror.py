"""거울자아 대화 라우터.

BE 가 조립한 컨텍스트를 받아 LLM 응답을 SSE 로 스트리밍한다.

실패 시점에 따라 응답 형태가 갈린다.
- 스트림 개시 전 실패: 아직 아무것도 보내지 않았으므로 HTTP 오류 상태코드
- 스트림 개시 후 실패: 이미 200 헤더가 나갔으므로 error 이벤트로 종료
"""
import logging
from collections.abc import AsyncIterator
from typing import Annotated

from fastapi import APIRouter, Depends
from fastapi.responses import StreamingResponse

from app.api.deps import get_provider
from app.core.exceptions import AIServiceError
from app.providers.base import LLMProvider, ProviderStreamChunk, StreamEnd
from app.schemas.mirror import (
    DoneEvent,
    ErrorEvent,
    MirrorChatMessageRequest,
    TokenEvent,
    Usage,
)

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/internal", tags=["mirror"])

# 프롬프트 본문은 S15P11B204-156 에서 확정한다. 여기서는 스트리밍 경로 검증에
# 필요한 최소 지시문만 둔다.
_INSTRUCTIONS = (
    "너는 사용자 본인의 말투와 성향을 반영한 '거울자아'다. "
    "아래 프로필을 참고해 사용자의 질문에 한국어로 답한다."
)


def _sse(event: TokenEvent | DoneEvent | ErrorEvent) -> str:
    """계약 이벤트를 SSE 한 건으로 직렬화한다."""
    return f"data: {event.model_dump_json(by_alias=True)}\n\n"


def _build_user_content(request: MirrorChatMessageRequest) -> str:
    """프로필·이력·질문을 하나의 입력으로 조립한다.

    retrieval.topK 는 Qdrant 검색에 쓰이나 검색 연동은 이 이슈 범위 밖이다.
    """
    profile = request.profile
    lines = [
        f"[프로필] {profile.ai_summary}",
        f"[말버릇] {', '.join(profile.word_habits)}",
        f"[말투 예시] {' / '.join(profile.style_samples)}",
    ]
    if request.history:
        turns = "\n".join(f"{item.role.value}: {item.content}" for item in request.history)
        lines.append(f"[최근 대화]\n{turns}")
    lines.append(f"[질문] {request.question}")
    return "\n".join(lines)


async def _events(
    first: ProviderStreamChunk, rest: AsyncIterator[ProviderStreamChunk]
) -> AsyncIterator[str]:
    """개시 성공 이후의 스트림을 SSE 로 변환한다."""

    def _to_event(chunk: ProviderStreamChunk) -> TokenEvent | DoneEvent:
        if isinstance(chunk, StreamEnd):
            return DoneEvent(
                content=chunk.content,
                usage=Usage(input=chunk.usage.input, output=chunk.usage.output),
            )
        return TokenEvent(delta=chunk.delta)

    try:
        yield _sse(_to_event(first))
        async for chunk in rest:
            yield _sse(_to_event(chunk))
    except AIServiceError as e:
        logger.warning("스트림 중단: %s", type(e).__name__)
        yield _sse(e.to_stream_event())
    except Exception:
        logger.exception("스트림 처리 중 예기치 못한 오류")
        yield _sse(AIServiceError().to_stream_event())


@router.post("/mirror-chats/messages")
async def create_mirror_chat_message(
    request: MirrorChatMessageRequest,
    provider: Annotated[LLMProvider, Depends(get_provider)],
) -> StreamingResponse:    
    """거울자아 응답을 SSE 로 스트리밍한다."""
    stream = provider.stream_text(
        instructions=_INSTRUCTIONS,
        user_content=_build_user_content(request),
    )

    # 첫 조각을 미리 당겨 개시 실패를 HTTP 오류로 처리한다.
    first = await anext(stream)

    return StreamingResponse(
        _events(first, stream),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "X-Accel-Buffering": "no",  # 프록시 버퍼링으로 토큰이 몰려 나가는 것 방지
        },
    )