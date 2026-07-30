"""provider adapter 검증. 실제 API 를 호출하지 않는다."""

from types import SimpleNamespace
from typing import Any

import httpx
import openai
import pytest

from app.core.config import Settings
from app.core.exceptions import (
    AIServiceError,
    OutputContractError,
    ProviderError,
    ProviderRateLimitError,
    ProviderTimeoutError,
)
from app.providers.base import LLMProvider, StreamEnd, TextChunk
from app.providers.fake import FakeLLMProvider
from app.providers.openai_provider import OpenAIProvider, translate_error
from app.schemas.analysis import AnalysisQueueMessage

QUEUE_MESSAGE = '{"jobId": 1, "userId": 2, "relationId": 3, "ownerName": "민서"}'


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


@pytest.fixture
def fast_retry(monkeypatch: pytest.MonkeyPatch) -> None:
    """재시도 대기를 줄여 테스트가 지연되지 않게 한다."""
    settings = Settings(
        _env_file=None,
        openai_api_key=None,
        provider_max_retries=2,
        provider_retry_base_delay=0.01,
    )
    monkeypatch.setattr(
        "app.providers.openai_provider.get_settings", lambda: settings
    )


# --- 테스트 대역 ---


class _StubStream:
    def __init__(self, chunks: list[Any]) -> None:
        self._chunks = chunks

    async def __aiter__(self) -> Any:
        for chunk in self._chunks:
            yield chunk


class _StubCompletions:
    """chat.completions.create 대역. 호출마다 side_effects 를 하나씩 소비한다."""

    def __init__(self, side_effects: list[Any]) -> None:
        self._side_effects = list(side_effects)
        self.call_count = 0

    async def create(self, **kwargs: Any) -> Any:
        self.call_count += 1
        effect = self._side_effects.pop(0)
        if isinstance(effect, Exception):
            raise effect
        if isinstance(effect, _StubStream):
            return effect
        return SimpleNamespace(
            choices=[SimpleNamespace(message=SimpleNamespace(content=effect))]
        )


def _provider(side_effects: list[Any]) -> tuple[OpenAIProvider, _StubCompletions]:
    completions = _StubCompletions(side_effects)
    client = SimpleNamespace(chat=SimpleNamespace(completions=completions))
    return OpenAIProvider(client=client), completions  # type: ignore[arg-type]


def _rate_limit_error() -> openai.RateLimitError:
    request = httpx.Request("POST", "https://api.openai.com/v1/chat/completions")
    return openai.RateLimitError(
        "rate limited", response=httpx.Response(429, request=request), body=None
    )


def _delta_chunk(text: str) -> Any:
    return SimpleNamespace(
        usage=None, choices=[SimpleNamespace(delta=SimpleNamespace(content=text))]
    )


def _usage_chunk(input_tokens: int, output_tokens: int) -> Any:
    return SimpleNamespace(
        usage=SimpleNamespace(
            prompt_tokens=input_tokens, completion_tokens=output_tokens
        ),
        choices=[],
    )


# --- 인터페이스 ---


def test_두_구현체가_동일_인터페이스를_따른다() -> None:
    assert issubclass(FakeLLMProvider, LLMProvider)
    assert issubclass(OpenAIProvider, LLMProvider)


def test_api_key_없으면_생성_실패(monkeypatch: pytest.MonkeyPatch) -> None:
    settings = Settings(_env_file=None, openai_api_key=None)
    monkeypatch.setattr(
        "app.providers.openai_provider.get_settings", lambda: settings
    )

    with pytest.raises(AIServiceError):
        OpenAIProvider()


# --- 오류 변환 ---


@pytest.mark.parametrize(
    ("sdk_error", "expected"),
    [
        (openai.APITimeoutError(request=None), ProviderTimeoutError),
        (_rate_limit_error(), ProviderRateLimitError),
        (RuntimeError("알 수 없는 오류"), ProviderError),
    ],
)
def test_sdk_예외_변환(sdk_error: Exception, expected: type) -> None:
    assert isinstance(translate_error(sdk_error), expected)


# --- 재시도 ---


@pytest.mark.anyio
async def test_일시적_오류는_재시도_후_성공(fast_retry: None) -> None:
    provider, completions = _provider(
        [openai.APITimeoutError(request=None), QUEUE_MESSAGE]
    )

    result = await provider.generate_structured(
        instructions="JSON 으로 답하라",
        user_content="입력",
        output_model=AnalysisQueueMessage,
    )

    assert result.owner_name == "민서"
    assert completions.call_count == 2


@pytest.mark.anyio
async def test_재시도_한도_초과시_예외(fast_retry: None) -> None:
    provider, completions = _provider([_rate_limit_error() for _ in range(3)])

    with pytest.raises(ProviderRateLimitError):
        await provider.generate_structured(
            instructions="JSON 으로 답하라",
            user_content="입력",
            output_model=AnalysisQueueMessage,
        )

    assert completions.call_count == 3  # 최초 1회 + 재시도 2회


@pytest.mark.anyio
async def test_재시도하지_않는_오류(fast_retry: None) -> None:
    provider, completions = _provider([RuntimeError("영구 오류")])

    with pytest.raises(ProviderError):
        await provider.generate_structured(
            instructions="JSON 으로 답하라",
            user_content="입력",
            output_model=AnalysisQueueMessage,
        )

    assert completions.call_count == 1


# --- 출력 계약 ---


@pytest.mark.anyio
@pytest.mark.parametrize(
    "content",
    [
        "이건 JSON 이 아닙니다",
        '{"jobId": 1}',  # 필수 필드 누락
        "",
        None,
    ],
)
async def test_계약_위반_응답은_output_contract_error(
    fast_retry: None, content: str | None
) -> None:
    provider, _ = _provider([content])

    with pytest.raises(OutputContractError):
        await provider.generate_structured(
            instructions="JSON 으로 답하라",
            user_content="입력",
            output_model=AnalysisQueueMessage,
        )


@pytest.mark.anyio
async def test_예외에_prompt_와_원문이_남지_않는다(fast_retry: None) -> None:
    원문 = "어제 뭐했어 진짜 피곤하다"
    provider, _ = _provider([RuntimeError(f"요청 실패: {원문}")])

    with pytest.raises(ProviderError) as exc_info:
        await provider.generate_structured(
            instructions="JSON 으로 답하라",
            user_content=원문,
            output_model=AnalysisQueueMessage,
        )

    assert 원문 not in str(exc_info.value)


# --- 스트리밍 ---


@pytest.mark.anyio
async def test_스트리밍_조각과_종료(fast_retry: None) -> None:
    stream = _StubStream(
        [_delta_chunk("나"), _delta_chunk("는"), _usage_chunk(10, 5)]
    )
    provider, _ = _provider([stream])

    chunks = [
        chunk
        async for chunk in provider.stream_text(
            instructions="답하라", user_content="질문"
        )
    ]

    assert chunks[:2] == [TextChunk(delta="나"), TextChunk(delta="는")]
    assert isinstance(chunks[-1], StreamEnd)
    assert chunks[-1].content == "나는"
    assert chunks[-1].usage.input == 10
    assert chunks[-1].usage.output == 5


@pytest.mark.anyio
async def test_스트림_개시_실패는_도메인_예외(fast_retry: None) -> None:
    provider, _ = _provider([openai.APITimeoutError(request=None) for _ in range(3)])

    with pytest.raises(ProviderTimeoutError):
        async for _ in provider.stream_text(
            instructions="답하라", user_content="질문"
        ):
            pass


# --- fake 구현체 ---


@pytest.mark.anyio
async def test_fake_오류_주입() -> None:
    provider = FakeLLMProvider(error=ProviderTimeoutError())

    with pytest.raises(ProviderTimeoutError):
        await provider.generate_structured(
            instructions="i", user_content="u", output_model=AnalysisQueueMessage
        )


@pytest.mark.anyio
async def test_fake_계약_위반_변환() -> None:
    provider = FakeLLMProvider(structured_response={"jobId": 1})

    with pytest.raises(OutputContractError):
        await provider.generate_structured(
            instructions="i", user_content="u", output_model=AnalysisQueueMessage
        )


@pytest.mark.anyio
async def test_fake_호출_인자_기록() -> None:
    provider = FakeLLMProvider(stream_deltas=["가", "나"])

    chunks = [
        chunk
        async for chunk in provider.stream_text(instructions="지시", user_content="입력")
    ]

    assert provider.calls[0].instructions == "지시"
    assert chunks[-1] == StreamEnd(content="가나", usage=chunks[-1].usage)