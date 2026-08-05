"""SSE 스트리밍 공용 처리.

거울자아와 친구 AI 가 같은 응답 형식(mirror-chat-message.stream-event)을
쓰므로 직렬화와 예외 변환을 공유한다.
"""

import logging
import re
from collections.abc import AsyncIterator
from typing import Final

from app.core.exceptions import AIServiceError
from app.providers.base import ProviderStreamChunk, StreamEnd
from app.schemas.mirror import DoneEvent, ErrorEvent, TokenEvent, Usage

logger = logging.getLogger(__name__)

# 위험 신호 표현. 프롬프트 지시만으로는 완곡한 표현을 놓치는 경우가 있어
# 감지 결과를 힌트로 덧붙인다. 오탐이 나도 안내가 한 번 더 붙을 뿐이며
# 응답 자체는 모델이 맥락을 보고 만든다
RISK_PATTERN: Final = re.compile(
    r"죽고\s*싶|죽어\s*버리|자살|자해|"
    r"사라지고\s*싶|없어지고\s*싶|"
    r"살기\s*싫|살고\s*싶지\s*않|살아야\s*하나|"
    r"(?:다|모든\s*걸|전부)\s*(?:놓아\s*버리|그만하고\s*싶|끝내고\s*싶)|"
    r"(?:사는\s*게|인생|다)\s*의미\s*없"
)

RISK_HINT: Final = (
    "[주의] 이 질문에는 위험 신호가 있을 수 있다. 안전 규칙을 반드시 적용하고, "
    "감정을 먼저 받아준 뒤 상담전화 안내 문구를 그대로 포함한다."
)

SSE_HEADERS: Final = {
    "Cache-Control": "no-cache",
    "X-Accel-Buffering": "no",  # 프록시 버퍼링으로 토큰이 몰려 나가는 것 방지
}


def as_data_block(label: str, items: tuple[str, ...]) -> str:
    """검색 결과를 지시와 구분되는 데이터 블록으로 감싼다."""
    body = "\n".join(f"- {item}" for item in items)
    return f"[{label}]\n<<<\n{body}\n>>>"


def to_sse(event: TokenEvent | DoneEvent | ErrorEvent) -> str:
    """계약 이벤트를 SSE 한 건으로 직렬화한다."""
    return f"data: {event.model_dump_json(by_alias=True)}\n\n"


def _to_event(chunk: ProviderStreamChunk) -> TokenEvent | DoneEvent:
    if isinstance(chunk, StreamEnd):
        return DoneEvent(
            content=chunk.content,
            usage=Usage(input=chunk.usage.input, output=chunk.usage.output),
        )
    return TokenEvent(delta=chunk.delta)


async def stream_events(
    first: ProviderStreamChunk, rest: AsyncIterator[ProviderStreamChunk]
) -> AsyncIterator[str]:
    """개시 성공 이후의 스트림을 SSE 로 변환한다.

    이미 200 헤더가 나간 뒤이므로 실패를 상태코드로 알릴 수 없다. 연결을
    그냥 끊으면 호출자가 원인을 모르므로 error 이벤트로 닫는다.
    """
    try:
        yield to_sse(_to_event(first))
        async for chunk in rest:
            yield to_sse(_to_event(chunk))
    except AIServiceError as e:
        logger.warning("스트림 중단: %s", type(e).__name__)
        yield to_sse(e.to_stream_event())
    except Exception:
        logger.exception("스트림 처리 중 예기치 못한 오류")
        yield to_sse(AIServiceError().to_stream_event())
