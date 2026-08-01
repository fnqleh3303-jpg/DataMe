"""OpenAI provider 구현체.

SDK 예외를 도메인 예외로 변환하고 재시도를 담당한다. 예외 메시지에는 원본
SDK 메시지를 옮기지 않고 `raise ... from e` 로만 연결한다. prompt·채팅 원문이
오류 메시지를 타고 로그로 흘러나가는 것을 막기 위해서다.
"""

import logging
from collections.abc import AsyncIterator

import openai
from openai import AsyncOpenAI
from pydantic import ValidationError

from app.core.config import get_settings
from app.core.exceptions import (
    AIServiceError,
    OutputContractError,
    ProviderError,
    ProviderRateLimitError,
    ProviderTimeoutError,
)
from app.core.retry import call_with_retry
from app.providers.base import (
    LLMProvider,
    ModelT,
    ProviderStreamChunk,
    StreamEnd,
    TextChunk,
    TokenUsage,
)

logger = logging.getLogger(__name__)

# _RETRYABLE = (ProviderTimeoutError, ProviderRateLimitError)

# ResultT = TypeVar("ResultT")


def translate_error(error: Exception) -> AIServiceError:
    """SDK 예외를 도메인 예외로 변환한다. 원본 메시지는 옮기지 않는다."""
    if isinstance(error, openai.APITimeoutError):
        return ProviderTimeoutError()
    if isinstance(error, openai.RateLimitError):
        return ProviderRateLimitError()
    return ProviderError()


# async def _call_with_retry[ResultT](
#     operation: Callable[[], Awaitable[ResultT]],
#     *,
#     max_retries: int,
#     base_delay: float,
# ) -> ResultT:
#     """일시적 오류에 한해 지수 백오프로 재시도한다."""
#     attempt = 0
#     while True:
#         try:
#             return await operation()
#         except _RETRYABLE:
#             if attempt >= max_retries:
#                 raise
#             delay = base_delay * (2**attempt)
#             attempt += 1
#             logger.warning("provider 재시도 %d회차, %.1f초 대기", attempt, delay)
#             await asyncio.sleep(delay)


class OpenAIProvider(LLMProvider):
    """OpenAI Chat Completions 기반 구현체.

    Args:
        client: 주입용. 미지정 시 설정값으로 생성한다.
    """

    def __init__(self, *, client: AsyncOpenAI | None = None) -> None:
        settings = get_settings()

        if client is None:
            if settings.openai_api_key is None:
                raise AIServiceError("OPENAI_API_KEY 가 설정되지 않았습니다")
            client = AsyncOpenAI(
                api_key=settings.openai_api_key.get_secret_value(),
                timeout=settings.request_timeout_seconds,
                max_retries=0,  # 재시도는 _call_with_retry 가 담당한다
            )

        self._client = client
        self._model = settings.openai_model
        self._max_retries = settings.provider_max_retries
        self._base_delay = settings.provider_retry_base_delay

    def _messages(self, instructions: str, user_content: str) -> list[dict[str, str]]:
        return [
            {"role": "system", "content": instructions},
            {"role": "user", "content": user_content},
        ]

    async def generate_structured(
        self,
        *,
        instructions: str,
        user_content: str,
        output_model: type[ModelT],
    ) -> ModelT:
        """JSON 모드로 응답을 받아 output_model 로 검증한다.

        JSON 모드는 instructions 에 JSON 이라는 단어가 포함돼야 동작한다.
        """

        async def _call() -> str | None:
            try:
                response = await self._client.chat.completions.create(
                    model=self._model,
                    messages=self._messages(instructions, user_content),
                    response_format={"type": "json_object"},
                )
            except Exception as e:
                raise translate_error(e) from e
            return response.choices[0].message.content

        content = await call_with_retry(
            _call, max_retries=self._max_retries, base_delay=self._base_delay
        )

        if not content:
            raise OutputContractError()

        try:
            return output_model.model_validate_json(content)
        except ValidationError as e:
            raise OutputContractError() from e

    async def stream_text(
        self,
        *,
        instructions: str,
        user_content: str,
    ) -> AsyncIterator[ProviderStreamChunk]:
        """토큰을 순차로 내보내고 마지막에 누적 전문과 사용량을 반환한다."""

        async def _open() -> openai.AsyncStream:
            try:
                return await self._client.chat.completions.create(
                    model=self._model,
                    messages=self._messages(instructions, user_content),
                    stream=True,
                    stream_options={"include_usage": True},
                )
            except Exception as e:
                raise translate_error(e) from e

        # 조각을 한 번이라도 내보낸 뒤에는 재시도할 수 없으므로 개시 단계만 재시도한다
        stream = await call_with_retry(
            _open, max_retries=self._max_retries, base_delay=self._base_delay
        )

        parts: list[str] = []
        usage = TokenUsage(input=0, output=0)

        try:
            async for chunk in stream:
                if chunk.usage is not None:
                    usage = TokenUsage(
                        input=chunk.usage.prompt_tokens,
                        output=chunk.usage.completion_tokens,
                    )
                if not chunk.choices:
                    continue
                delta = chunk.choices[0].delta.content
                if delta:
                    parts.append(delta)
                    yield TextChunk(delta=delta)
        except Exception as e:
            raise translate_error(e) from e

        yield StreamEnd(content="".join(parts), usage=usage)