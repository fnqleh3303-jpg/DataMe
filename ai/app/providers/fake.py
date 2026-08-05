"""테스트용 provider 구현체.

실제 API 를 호출하지 않고 미리 지정한 응답이나 오류를 돌려준다. 호출 인자를
기록하므로 상위 계층이 무엇을 넘겼는지 검증할 때도 쓴다.
"""

from collections.abc import AsyncIterator
from dataclasses import dataclass
from typing import Any

from pydantic import ValidationError

from app.core.exceptions import OutputContractError
from app.providers.base import (
    LLMProvider,
    ModelT,
    ProviderStreamChunk,
    StreamEnd,
    TextChunk,
    TokenUsage,
)

_ZERO_USAGE = TokenUsage(input=0, output=0)


@dataclass
class FakeCall:
    """provider 에 전달된 호출 인자."""

    instructions: str
    user_content: str


class FakeLLMProvider(LLMProvider):
    """지정한 응답·오류를 재현하는 provider.

    Args:
        structured_response: generate_structured 가 돌려줄 원시 dict.
        stream_deltas: stream_text 가 순서대로 내보낼 조각.
        error: 지정 시 두 메서드 모두 호출 즉시 이 예외를 발생시킨다.
        usage: StreamEnd 에 실을 토큰 사용량.
    """

    def __init__(
        self,
        *,
        structured_response: dict[str, Any] | None = None,
        stream_deltas: list[str] | None = None,
        error: Exception | None = None,
        usage: TokenUsage = _ZERO_USAGE,
    ) -> None:
        self._structured_response = structured_response
        self._stream_deltas = stream_deltas or []
        self._error = error
        self._usage = usage
        self.calls: list[FakeCall] = []

    async def generate_structured(
        self,
        *,
        instructions: str,
        user_content: str,
        output_model: type[ModelT],
        temperature: float | None = None,
    ) -> ModelT:
        self.calls.append(FakeCall(instructions, user_content))

        if self._error is not None:
            raise self._error

        if self._structured_response is None:
            raise AssertionError("structured_response 가 지정되지 않았습니다")

        try:
            return output_model.model_validate(self._structured_response)
        except ValidationError as e:
            raise OutputContractError() from e

    async def stream_text(
        self,
        *,
        instructions: str,
        user_content: str,
    ) -> AsyncIterator[ProviderStreamChunk]:
        self.calls.append(FakeCall(instructions, user_content))

        if self._error is not None:
            raise self._error

        for delta in self._stream_deltas:
            yield TextChunk(delta=delta)

        yield StreamEnd(content="".join(self._stream_deltas), usage=self._usage)
