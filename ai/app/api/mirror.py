"""거울자아 대화 라우터.

BE 가 조립한 컨텍스트를 받아 LLM 응답을 SSE 로 스트리밍한다.

실패 시점에 따라 응답 형태가 갈린다.
- 스트림 개시 전 실패: 아직 아무것도 보내지 않았으므로 HTTP 오류 상태코드
- 스트림 개시 후 실패: 이미 200 헤더가 나갔으므로 error 이벤트로 종료
"""
import logging
from collections.abc import AsyncIterator
from dataclasses import dataclass
from typing import Annotated, Final

from fastapi import APIRouter, Depends
from fastapi.responses import StreamingResponse

from app.analysis.embedding import Embedder, OpenAIEmbedder
from app.analysis.vector_store import (
    TYPE_KNOWLEDGE,
    TYPE_STYLE,
    fetch_representative_samples,
    search_chunks,
)
from app.api.deps import get_embedder, get_provider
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

# 말투는 few-shot 예시라 소수면 충분하다. 지식은 답변 내용을 좌우하므로
# 요청받은 topK 를 그대로 쓴다
_STYLE_SEARCH_LIMIT: Final = 3
_REPRESENTATIVE_LIMIT: Final = 3

# 프롬프트 본문은 S15P11B204-156 에서 확정한다. 여기서는 스트리밍 경로 검증에
# 필요한 최소 지시문만 둔다.
_INSTRUCTIONS = (
    "너는 사용자 본인의 말투와 성향을 반영한 '거울자아'다. "
    "아래 프로필을 참고해 사용자의 질문에 한국어로 답한다."
)


def _sse(event: TokenEvent | DoneEvent | ErrorEvent) -> str:
    """계약 이벤트를 SSE 한 건으로 직렬화한다."""
    return f"data: {event.model_dump_json(by_alias=True)}\n\n"

@dataclass(frozen=True)
class RetrievedContext:
    """검색으로 모은 응답 재료."""

    knowledge: tuple[str, ...] = ()
    style: tuple[str, ...] = ()
    representative: tuple[str, ...] = ()


async def _retrieve(
    request: MirrorChatMessageRequest, embedder: Embedder
) -> RetrievedContext:
    """질문과 관련된 지식·말투를 모은다.

    검색에 실패해도 예외를 올리지 않는다. 컨텍스트가 없다고 대화를 끊으면
    사용자 입장에서는 서비스가 멈춘 것과 같다. 프로필과 최근 이력만으로도
    그 사람다운 답을 만들 수 있으므로 빈 컨텍스트로 진행한다.
    """
    try:
        knowledge = await search_chunks(
            request.question,
            user_id=request.user_id,
            embedder=embedder,
            chunk_type=TYPE_KNOWLEDGE,
            top_k=request.retrieval.top_k,
        )
        style = await search_chunks(
            request.question,
            user_id=request.user_id,
            embedder=embedder,
            chunk_type=TYPE_STYLE,
            top_k=_STYLE_SEARCH_LIMIT,
        )
        representative = await fetch_representative_samples(
            user_id=request.user_id, limit=_REPRESENTATIVE_LIMIT
        )
    except AIServiceError as e:
        logger.warning("컨텍스트 검색을 건너뜁니다: %s", type(e).__name__)
        return RetrievedContext()

    return RetrievedContext(
        knowledge=tuple(knowledge),
        style=tuple(style),
        representative=tuple(representative),
    )

def _build_user_content(
    request: MirrorChatMessageRequest, context: RetrievedContext
) -> str:
    """프로필·이력·질문을 하나의 입력으로 조립한다.

    retrieval.topK 는 Qdrant 검색에 쓰이나 검색 연동은 이 이슈 범위 밖이다.
    """
    profile = request.profile
    lines = [
        f"[프로필] {profile.ai_summary}",
        f"[말버릇] {', '.join(profile.word_habits)}",
    ]

    if context.knowledge:
        lines.append("[관련 정보]\n" + "\n".join(context.knowledge))
    if context.style or context.representative:
        samples = list(context.style) + list(context.representative)
        lines.append("[말투 예시] " + " / ".join(samples))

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
    embedder: Annotated[Embedder, Depends(get_embedder)],
) -> StreamingResponse: 
    """거울자아 응답을 SSE 로 스트리밍한다."""
    context = await _retrieve(request, embedder or OpenAIEmbedder())

    stream = provider.stream_text(
        instructions=_INSTRUCTIONS,
        user_content=_build_user_content(request, context),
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