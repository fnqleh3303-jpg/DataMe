"""거울자아 라우터 검증. 실제 API 를 호출하지 않는다."""

import json
from collections.abc import AsyncIterator, Iterator
from contextlib import contextmanager
from pathlib import Path
from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.api.deps import get_provider
from app.core.config import Settings
from app.core.exceptions import (
    AIServiceError,
    ProviderError,
    ProviderRateLimitError,
    ProviderTimeoutError,
    RetrievalError,
)
from app.main import app
from app.providers.base import (
    LLMProvider,
    ProviderStreamChunk,
    TextChunk,
    TokenUsage,
)
from app.providers.fake import FakeLLMProvider

ENDPOINT = "/internal/mirror-chats/messages"
FIXTURES_DIR = Path(__file__).resolve().parent / "fixtures"


def _fixture(kind: str) -> Any:
    path = FIXTURES_DIR / f"mirror-chat-message.request.{kind}.json"
    return json.loads(path.read_text(encoding="utf-8"))


def _events(body: str) -> list[dict[str, Any]]:
    """SSE 응답 본문을 이벤트 목록으로 파싱한다."""
    return [
        json.loads(line.removeprefix("data: "))
        for line in body.splitlines()
        if line.startswith("data: ")
    ]


TEST_API_KEY = "test-internal-key"


@pytest.fixture(autouse=True)
def _fixed_internal_key(monkeypatch: pytest.MonkeyPatch) -> None:
    """.env 의 실제 키와 무관하게 고정 키로 검증한다 (CI 대응)."""
    settings = Settings(_env_file=None, internal_api_key=TEST_API_KEY)
    monkeypatch.setattr("app.api.deps.get_settings", lambda: settings)
    monkeypatch.setattr("app.main.ensure_collection", _noop)

async def _noop() -> None:
    """lifespan 의 Qdrant 준비를 건너뛴다."""

@contextmanager
def _client(
    provider: LLMProvider, *, api_key: str | None = TEST_API_KEY
) -> Iterator[TestClient]:
    """provider 를 교체하고 내부 인증 헤더를 붙인 클라이언트를 연다."""
    app.dependency_overrides[get_provider] = lambda: provider
    try:
        with TestClient(app) as client:
            if api_key is not None:
                client.headers["X-Internal-Api-Key"] = api_key
            yield client
    finally:
        app.dependency_overrides.clear()


class _FailingMidStream(LLMProvider):
    """조각을 하나 내보낸 뒤 실패하는 provider."""

    def __init__(self, error: Exception) -> None:
        self._error = error

    async def generate_structured(self, *args: Any, **kwargs: Any) -> Any:
        raise NotImplementedError

    async def stream_text(
        self, *, instructions: str, user_content: str
    ) -> AsyncIterator[ProviderStreamChunk]:
        yield TextChunk(delta="나")
        raise self._error


# --- 정상 경로 ---


def test_정상_fixture_요청은_스트리밍_성공() -> None:
    provider = FakeLLMProvider(
        stream_deltas=["너", "는"], usage=TokenUsage(input=10, output=5)
    )

    with _client(provider) as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    assert response.status_code == 200
    assert response.headers["content-type"].startswith("text/event-stream")

    events = _events(response.text)

    assert [e["type"] for e in events] == ["token", "token", "done"]
    assert events[-1]["content"] == "너는"
    assert events[-1]["usage"] == {"input": 10, "output": 5}


def test_프로필과_질문이_provider_에_전달된다() -> None:
    provider = FakeLLMProvider(stream_deltas=["응"])
    payload = _fixture("valid")

    with _client(provider) as client:
        client.post(ENDPOINT, json=payload)

    user_content = provider.calls[0].user_content

    assert payload["question"] in user_content
    assert payload["profile"]["aiSummary"] in user_content


# --- 입력 검증 ---


def test_실패_fixture_요청은_422_거부() -> None:
    provider = FakeLLMProvider(stream_deltas=["응"])

    with _client(provider) as client:
        response = client.post(ENDPOINT, json=_fixture("invalid"))

    assert response.status_code == 422
    assert provider.calls == []  # provider 까지 도달하지 않는다


@pytest.mark.parametrize(
    "override",
    [
        {"chatId": "숫자아님"},
        {"question": ""},
        {"unexpected": "정의되지 않은 필드"},
    ],
)
def test_계약_위반_요청_거부(override: dict[str, Any]) -> None:
    provider = FakeLLMProvider(stream_deltas=["응"])

    with _client(provider) as client:
        response = client.post(ENDPOINT, json={**_fixture("valid"), **override})

    assert response.status_code == 422


# --- 개시 전 실패: HTTP 상태코드 ---


@pytest.mark.parametrize(
    ("error", "expected_status"),
    [
        (ProviderTimeoutError(), 503),
        (ProviderRateLimitError(), 429),
        (ProviderError(), 502),
        (RetrievalError(), 502),
        (AIServiceError(), 500),
    ],
)
def test_개시_실패는_지정_상태코드(
    error: AIServiceError, expected_status: int
) -> None:
    with _client(FakeLLMProvider(error=error)) as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    assert response.status_code == expected_status
    assert response.json()["message"] == error.message


# --- 개시 후 실패: error 이벤트 ---


@pytest.mark.parametrize(
    ("error", "expected_code"),
    [
        (ProviderError(), "LLM_FAILED"),
        (RetrievalError(), "RETRIEVAL_FAILED"),
        (AIServiceError(), "INTERNAL_ERROR"),
    ],
)
def test_중간_실패는_error_이벤트로_종료(
    error: AIServiceError, expected_code: str
) -> None:
    with _client(_FailingMidStream(error)) as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    assert response.status_code == 200  # 이미 헤더가 나간 뒤이므로 200 유지

    events = _events(response.text)

    assert [e["type"] for e in events] == ["token", "error"]
    assert events[-1]["errorCode"] == expected_code


def test_예기치_못한_오류도_error_이벤트로_종료() -> None:
    with _client(_FailingMidStream(RuntimeError("알 수 없는 오류"))) as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    events = _events(response.text)

    assert events[-1]["type"] == "error"
    assert events[-1]["errorCode"] == "INTERNAL_ERROR"


# --- 민감 데이터 미노출 ---


def test_오류_응답에_질문_원문이_남지_않는다() -> None:
    payload = _fixture("valid")

    with _client(FakeLLMProvider(error=ProviderError())) as client:
        response = client.post(ENDPOINT, json=payload)

    assert payload["question"] not in response.text


def test_검증_실패_응답에_질문_원문이_남지_않는다() -> None:
    """FastAPI 는 위반된 필드의 값만 보고하므로 다른 필드는 노출되지 않는다."""
    payload = _fixture("valid")
    payload["retrieval"]["topK"] = 21

    with _client(FakeLLMProvider(stream_deltas=["응"])) as client:
        response = client.post(ENDPOINT, json=payload)

    assert response.status_code == 422
    assert payload["question"] not in response.text


# --- 내부 인증 ---


def test_유효한_키는_통과() -> None:
    provider = FakeLLMProvider(stream_deltas=["응"])

    with _client(provider) as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    assert response.status_code == 200
    assert len(provider.calls) == 1


@pytest.mark.parametrize("api_key", [None, "wrong-key"])
def test_키_누락_또는_불일치는_401(api_key: str | None) -> None:
    provider = FakeLLMProvider(stream_deltas=["응"])

    with _client(provider, api_key=api_key) as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    assert response.status_code == 401
    assert provider.calls == []  # provider 까지 도달하지 않는다


def test_키_미설정이면_401(monkeypatch: pytest.MonkeyPatch) -> None:
    settings = Settings(_env_file=None, internal_api_key=None)
    monkeypatch.setattr("app.api.deps.get_settings", lambda: settings)

    with _client(FakeLLMProvider(stream_deltas=["응"])) as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    assert response.status_code == 401


def test_health_는_키_없이_접근_가능() -> None:
    with _client(FakeLLMProvider(stream_deltas=["응"]), api_key=None) as client:
        response = client.get("/health")

    assert response.status_code == 200


def test_인증이_본문_검증보다_먼저_수행된다() -> None:
    """키가 틀리면 본문이 잘못돼도 422 가 아닌 401 이 나간다."""
    with _client(FakeLLMProvider(stream_deltas=["응"]), api_key="wrong-key") as client:
        response = client.post(ENDPOINT, json={})

    assert response.status_code == 401


def test_인증_실패_응답에_키_값이_남지_않는다() -> None:
    with _client(FakeLLMProvider(stream_deltas=["응"]), api_key="wrong-key") as client:
        response = client.post(ENDPOINT, json=_fixture("valid"))

    assert TEST_API_KEY not in response.text
    assert "wrong-key" not in response.text    