"""Gemini provider 구현체.

GMS 를 경유해 Gemini 를 호출한다. OpenAI 와 달리 구조화 출력을 SDK 가
직접 지원해서 Pydantic 모델을 그대로 넘길 수 있다.

SDK 예외를 도메인 예외로 변환하고 재시도를 담당한다. 예외 메시지에는
원본 SDK 메시지를 옮기지 않고 `raise ... from e` 로만 연결한다.
"""

import logging
from collections.abc import AsyncIterator
from typing import Any

from google import genai
from google.genai import errors as genai_errors
from google.genai import types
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

_RATE_LIMIT_STATUS = 429
_TIMEOUT_STATUS = 504


def translate_error(error: Exception) -> AIServiceError:
    """SDK 예외를 도메인 예외로 변환한다. 원본 메시지는 옮기지 않는다."""
    if isinstance(error, genai_errors.APIError):
        if error.code == _RATE_LIMIT_STATUS:
            return ProviderRateLimitError()
        if error.code == _TIMEOUT_STATUS:
            return ProviderTimeoutError()
    if isinstance(error, TimeoutError):
        return ProviderTimeoutError()
    return ProviderError()

def _diagnose(response: types.GenerateContentResponse) -> str:
    """검증 실패 원인 추적용 요약.

    thoughts_token_count 가 크고 finish_reason 이 MAX_TOKENS 면
    thinking 이 출력 예산을 잠식한 것이다.
    """
    candidate = (response.candidates or [None])[0]
    usage = response.usage_metadata

    return (
        f"finish_reason={getattr(candidate, 'finish_reason', None)}, "
        f"prompt_tokens={getattr(usage, 'prompt_token_count', None)}, "
        f"thoughts_tokens={getattr(usage, 'thoughts_token_count', None)}, "
        f"output_tokens={getattr(usage, 'candidates_token_count', None)}"
    )

class GeminiProvider(LLMProvider):
    """Gemini 기반 구현체.

    Args:
        client: 주입용. 미지정 시 설정값으로 생성한다.
    """

    def __init__(self, *, client: genai.Client | None = None) -> None:
        settings = get_settings()

        if client is None:
            if settings.openai_api_key is None:
                raise AIServiceError("API 키가 설정되지 않았습니다")

            http_options: dict[str, Any] = {
                "timeout": int(settings.request_timeout_seconds * 1000)
            }
            if settings.gemini_base_url:
                http_options["base_url"] = settings.gemini_base_url

            client = genai.Client(
                api_key=settings.openai_api_key.get_secret_value(),
                http_options=http_options,
            )

        self._client = client
        self._model = settings.gemini_model
        self._max_retries = settings.provider_max_retries
        self._base_delay = settings.provider_retry_base_delay

    async def generate_structured(
        self,
        *,
        instructions: str,
        user_content: str,
        output_model: type[ModelT],
        temperature: float | None = None,
    ) -> ModelT:
        """구조화 응답을 생성한다.

        SDK 가 response_schema 를 지원하지만 쓰지 않는다. Pydantic 모델이
        extra="forbid" 라 스키마에 additionalProperties 가 포함되는데
        Gemini API 가 이를 거부하기 때문이다. OpenAI provider 와 동일하게
        JSON 모드로 받아 Pydantic 으로 검증한다.
        """

        config = types.GenerateContentConfig(
            system_instruction=instructions,
            response_mime_type="application/json",
            temperature=temperature,
            max_output_tokens=4096,
                thinking_config=types.ThinkingConfig(thinking_budget=0),
        )

        async def _call() -> types.GenerateContentResponse:
            try:
                return await self._client.aio.models.generate_content(
                    model=self._model, contents=user_content, config=config
                )
            except Exception as e:
                raise translate_error(e) from e

        response = await call_with_retry(
            _call, max_retries=self._max_retries, base_delay=self._base_delay
        )
        content = response.text

        if not content:
            logger.warning(
                "빈 응답을 받았습니다: model=%s, schema=%s, %s",
                self._model,
                output_model.__name__,
                _diagnose(response),
            )
            raise OutputContractError()

        try:
            return output_model.model_validate_json(content)
        except ValidationError as e:
            logger.warning(
                "구조화 응답 검증에 실패했습니다: model=%s, schema=%s, %s, errors=%s",
                self._model,
                output_model.__name__,
                _diagnose(response),
                e.errors(include_url=False),
            )
            raise OutputContractError() from e

    async def stream_text(
        self,
        *,
        instructions: str,
        user_content: str,
    ) -> AsyncIterator[ProviderStreamChunk]:
        """토큰을 순차로 내보내고 마지막에 누적 전문과 사용량을 반환한다.

        주의: GMS 를 경유할 때 응답 첫 조각의 앞부분이 유실된다. 같은 요청을
        비스트리밍(generate_content)으로 보내면 온전한 응답이 오므로 프록시의
        스트림 중계 문제로 보인다. 사용자에게 응답 첫머리가 잘려 보이므로
        거울자아 채팅에는 사용하지 않는다.
        """
        config = types.GenerateContentConfig(system_instruction=instructions)

        async def _open() -> Any:
            try:
                return await self._client.aio.models.generate_content_stream(
                    model=self._model, contents=user_content, config=config
                )
            except Exception as e:
                raise translate_error(e) from e

        # 조각을 내보낸 뒤에는 재시도할 수 없으므로 개시 단계만 재시도한다
        stream = await call_with_retry(
            _open, max_retries=self._max_retries, base_delay=self._base_delay
        )

        parts: list[str] = []
        usage = TokenUsage(input=0, output=0)

        try:
            async for chunk in stream:
                if chunk.usage_metadata is not None:
                    usage = TokenUsage(
                        input=chunk.usage_metadata.prompt_token_count or 0,
                        output=chunk.usage_metadata.candidates_token_count or 0,
                    )
                if chunk.text:
                    parts.append(chunk.text)
                    yield TextChunk(delta=chunk.text)
        except Exception as e:
            raise translate_error(e) from e

        yield StreamEnd(content="".join(parts), usage=usage)
