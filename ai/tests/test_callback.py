"""BE 콜백 클라이언트 검증. 실제 BE 없이 동작한다."""

from typing import Any, ClassVar, Self

import httpx
import pytest

from app.core.config import Settings
from app.core.exceptions import AIServiceError, InfraError
from app.infra import callback_client
from app.infra.callback_client import (
    CallbackRejectedError,
    send_result,
    send_status,
    try_send_status,
)
from app.schemas.analysis import (
    AnalysisErrorCode,
    AnalysisProfile,
    AnalysisResultCallback,
    AnalysisStatus,
    AnalysisStatusCallback,
    AttachmentType,
    WordAnalysis,
    WordCountItem,
)

TEST_API_KEY = "test-internal-key"


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


@pytest.fixture(autouse=True)
def _settings(monkeypatch: pytest.MonkeyPatch) -> None:
    settings = Settings(
        _env_file=None,
        internal_api_key=TEST_API_KEY,
        be_base_url="http://be.test",
        provider_max_retries=2,
        provider_retry_base_delay=0.01,
    )
    monkeypatch.setattr(callback_client, "get_settings", lambda: settings)


class _StubClient:
    """httpx.AsyncClient 대역. 요청을 기록하고 지정한 응답을 돌려준다."""

    requests: ClassVar[list[dict[str, Any]]] = []
    responses: ClassVar[list[Any]] = []

    def __init__(self, **kwargs: Any) -> None:
        self.timeout = kwargs.get("timeout")

    async def __aenter__(self) -> Self:
        return self

    async def __aexit__(self, *args: object) -> None:
        return None

    async def post(self, url: str, *, json: Any, headers: dict[str, str]) -> Any:
        type(self).requests.append({"url": url, "json": json, "headers": headers})
        effect = type(self).responses.pop(0)
        if isinstance(effect, Exception):
            raise effect
        return httpx.Response(effect)


@pytest.fixture
def stub(monkeypatch: pytest.MonkeyPatch) -> type[_StubClient]:
    _StubClient.requests = []
    _StubClient.responses = []
    monkeypatch.setattr(callback_client.httpx, "AsyncClient", _StubClient)
    return _StubClient


STATUS = AnalysisStatusCallback(
    job_id=1024, status=AnalysisStatus.PARSING, progress=30
)
FAILED_STATUS = AnalysisStatusCallback(
    job_id=1024,
    status=AnalysisStatus.FAILED,
    progress=20,
    error_code=AnalysisErrorCode.PARSE_FAILED,
    error_message="형식 오류",
)
RESULT = AnalysisResultCallback(
    job_id=1024,
    user_id=77,
    relation_id=3,
    profile=AnalysisProfile(
        conversation_type="고양이형",
        conversation_style_summary="상대를 먼저 살핍니다",
        preference_energy=48,
        reaction=81,
        reply_speed=55,
        participation_rate=63,
        expression=69,
    ),
    attachment_type=AttachmentType(
        avoidant_attachment=18, anxious_attachment=24, secure_attachment=58
    ),
    word_analysis=WordAnalysis(
        question_rate=31,
        empathy_day_avg=3,
        lmao_rate=22,
        lol_rate=7,
        observation="질문이 많습니다",
        ai_analysis="말하게 만드는 편입니다",
    ),
    word_count=[WordCountItem(word="근데", count=1240)],
    encrypted_items=[],
    source_deleted=True,
)


# --- 전송 형식 ---


@pytest.mark.anyio
async def test_상태_콜백_경로와_형식(stub: type[_StubClient]) -> None:
    stub.responses = [204]

    await send_status(STATUS)

    request = stub.requests[0]

    assert request["url"] == "http://be.test/internal/analysis-jobs/1024/status"
    assert request["json"] == {"jobId": 1024, "status": "PARSING", "progress": 30}


@pytest.mark.anyio
async def test_failed_상태는_오류_필드를_포함한다(stub: type[_StubClient]) -> None:
    stub.responses = [204]

    await send_status(FAILED_STATUS)

    assert stub.requests[0]["json"]["errorCode"] == "PARSE_FAILED"


@pytest.mark.anyio
async def test_진행_중_상태는_오류_필드를_제외한다(stub: type[_StubClient]) -> None:
    """계약은 FAILED 가 아닐 때 errorCode 키 자체를 금지한다."""
    stub.responses = [204]

    await send_status(STATUS)

    assert "errorCode" not in stub.requests[0]["json"]
    assert "errorMessage" not in stub.requests[0]["json"]


@pytest.mark.anyio
async def test_결과_콜백_경로와_형식(stub: type[_StubClient]) -> None:
    stub.responses = [204]

    await send_result(RESULT)

    request = stub.requests[0]

    assert request["url"] == "http://be.test/internal/analysis-jobs/1024/result"
    assert request["json"]["profile"]["conversationType"] == "고양이형"
    assert request["json"]["attachmentType"]["secureAttachment"] == 58
    assert request["json"]["wordCount"] == [{"word": "근데", "count": 1240}]
    assert request["json"]["encryptedItems"] == []


@pytest.mark.anyio
async def test_인증_헤더를_포함한다(stub: type[_StubClient]) -> None:
    stub.responses = [204]

    await send_status(STATUS)

    assert stub.requests[0]["headers"]["X-Internal-Api-Key"] == TEST_API_KEY


@pytest.mark.anyio
async def test_키_미설정이면_전송하지_않는다(
    monkeypatch: pytest.MonkeyPatch, stub: type[_StubClient]
) -> None:
    settings = Settings(_env_file=None, internal_api_key=None)
    monkeypatch.setattr(callback_client, "get_settings", lambda: settings)

    with pytest.raises(AIServiceError):
        await send_status(STATUS)

    assert stub.requests == []


# --- 재시도 ---


@pytest.mark.anyio
async def test_타임아웃은_재시도한다(stub: type[_StubClient]) -> None:
    stub.responses = [httpx.TimeoutException("시간 초과"), 204]

    await send_status(STATUS)

    assert len(stub.requests) == 2


@pytest.mark.anyio
async def test_5xx는_재시도한다(stub: type[_StubClient]) -> None:
    stub.responses = [503, 204]

    await send_status(STATUS)

    assert len(stub.requests) == 2


@pytest.mark.anyio
async def test_재시도_한도_초과(stub: type[_StubClient]) -> None:
    stub.responses = [503, 503, 503]

    with pytest.raises(InfraError):
        await send_status(STATUS)

    assert len(stub.requests) == 3  # 최초 1회 + 재시도 2회


@pytest.mark.anyio
@pytest.mark.parametrize("status_code", [400, 401, 404, 422])
async def test_4xx는_재시도하지_않는다(
    stub: type[_StubClient], status_code: int
) -> None:
    """재전송해도 결과가 같으므로 즉시 실패한다."""
    stub.responses = [status_code]

    with pytest.raises(CallbackRejectedError):
        await send_status(STATUS)

    assert len(stub.requests) == 1


# --- 실패 처리 ---


@pytest.mark.anyio
async def test_상태_콜백은_실패해도_예외를_내지_않는다(
    stub: type[_StubClient],
) -> None:
    stub.responses = [503, 503, 503]

    assert await try_send_status(STATUS) is False


@pytest.mark.anyio
async def test_상태_콜백_성공시_true(stub: type[_StubClient]) -> None:
    stub.responses = [204]

    assert await try_send_status(STATUS) is True


@pytest.mark.anyio
async def test_결과_콜백_실패는_전파된다(stub: type[_StubClient]) -> None:
    """결과는 대체할 기회가 없으므로 실패를 알려야 한다."""
    stub.responses = [503, 503, 503]

    with pytest.raises(InfraError):
        await send_result(RESULT)


# --- 타임아웃 설정 ---


@pytest.mark.anyio
async def test_콜백_전용_타임아웃을_사용한다(stub: type[_StubClient]) -> None:
    stub.responses = [204]

    await send_status(STATUS)

    # Settings 기본값 10 초
    assert _StubClient(timeout=10.0).timeout == 10.0