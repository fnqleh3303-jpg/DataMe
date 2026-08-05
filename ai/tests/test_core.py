"""공통 기반(설정·예외·로깅) 검증."""

import logging

import pytest
from fastapi.testclient import TestClient
from pydantic import ValidationError

from app.core.config import Settings, get_settings
from app.core.exceptions import (
    AIServiceError,
    ChatParseError,
    DecryptionError,
    ProviderError,
    ProviderRateLimitError,
    ProviderTimeoutError,
    RetrievalError,
)
from app.core.logging import SensitiveDataFilter
from app.main import app
from app.schemas.analysis import AnalysisErrorCode, AnalysisStatus
from app.schemas.mirror import StreamErrorCode

_ENV_KEYS = ("OPENAI_API_KEY", "LOG_LEVEL", "REQUEST_TIMEOUT_SECONDS")

# --- 설정 ---


def test_env_없이_기본값으로_기동(monkeypatch: pytest.MonkeyPatch) -> None:
    for key in _ENV_KEYS:
        monkeypatch.delenv(key, raising=False)

    settings = Settings(_env_file=None)

    assert settings.log_level == "INFO"
    assert settings.request_timeout_seconds == 30.0
    assert settings.openai_api_key is None


def test_환경변수_반영(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("LOG_LEVEL", "DEBUG")
    monkeypatch.setenv("REQUEST_TIMEOUT_SECONDS", "5")

    settings = Settings(_env_file=None)

    assert settings.log_level == "DEBUG"
    assert settings.request_timeout_seconds == 5.0


@pytest.mark.parametrize(
    ("key", "value"),
    [
        ("LOG_LEVEL", "VERBOSE"),
        ("REQUEST_TIMEOUT_SECONDS", "0"),
        ("REQUEST_TIMEOUT_SECONDS", "-1"),
        ("REQUEST_TIMEOUT_SECONDS", "매우김"),
    ],
)
def test_잘못된_설정값_거부(
    monkeypatch: pytest.MonkeyPatch, key: str, value: str
) -> None:
    monkeypatch.setenv(key, value)

    with pytest.raises(ValidationError):
        Settings(_env_file=None)


def test_api_key_는_문자열_변환시_가려진다(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("OPENAI_API_KEY", "sk-realsecretvalue0000")

    settings = Settings(_env_file=None)

    assert "realsecret" not in str(settings)
    assert settings.openai_api_key is not None
    assert settings.openai_api_key.get_secret_value() == "sk-realsecretvalue0000"


def test_설정은_싱글턴() -> None:
    assert get_settings() is get_settings()


# --- 예외 매핑 ---


@pytest.mark.parametrize(
    ("error", "http_status", "analysis_code"),
    [
        (DecryptionError(), 422, AnalysisErrorCode.DECRYPTION_FAILED),
        (ChatParseError(), 422, AnalysisErrorCode.PARSE_FAILED),
        (ProviderError(), 502, AnalysisErrorCode.LLM_FAILED),
        (ProviderTimeoutError(), 503, AnalysisErrorCode.LLM_FAILED),
        (ProviderRateLimitError(), 429, AnalysisErrorCode.LLM_FAILED),
        (RetrievalError(), 502, AnalysisErrorCode.VECTOR_STORE_FAILED),
        (AIServiceError(), 500, AnalysisErrorCode.INTERNAL_ERROR),
    ],
)
def test_예외_상태코드와_분석_errorcode_매핑(
    error: AIServiceError, http_status: int, analysis_code: AnalysisErrorCode
) -> None:
    assert error.http_status == http_status

    callback = error.to_status_callback(job_id=1, progress=10)

    assert callback.status is AnalysisStatus.FAILED
    assert callback.error_code is analysis_code
    assert callback.error_message == error.message


@pytest.mark.parametrize(
    ("error", "stream_code"),
    [
        (ProviderError(), StreamErrorCode.LLM_FAILED),
        (RetrievalError(), StreamErrorCode.RETRIEVAL_FAILED),
        (AIServiceError(), StreamErrorCode.INTERNAL_ERROR),
    ],
)
def test_예외_스트림_errorcode_매핑(
    error: AIServiceError, stream_code: StreamErrorCode
) -> None:
    assert error.to_stream_event().error_code is stream_code


# --- 로깅 ---


def _filtered(message: str, *args: object) -> str:
    record = logging.LogRecord(
        name="test",
        level=logging.INFO,
        pathname=__file__,
        lineno=1,
        msg=message,
        args=args,
        exc_info=None,
    )
    SensitiveDataFilter().filter(record)
    return record.getMessage()


@pytest.mark.parametrize(
    ("message", "leaked"),
    [
        ("호출 sk-abcdefghijklmnopqrstuvwxyz 완료", "sk-abcdefghijklmnopqrstuvwxyz"),
        ("Authorization: Bearer abcdefghijklmnop", "abcdefghijklmnop"),
        ("Authorization: Basic dXNlcjpwYXNzd29yZA==", "dXNlcjpwYXNzd29yZA=="),
        ("api_key=sk-abcdefghijklmnopqrst", "sk-abcdefghijklmnopqrst"),
        ("access-token: qwertyuiopasdfgh", "qwertyuiopasdfgh"),
        ("Bearer zxcvbnmasdfghjkl", "zxcvbnmasdfghjkl"),
    ],
)
def test_자격증명_마스킹(message: str, leaked: str) -> None:
    filtered = _filtered(message)

    assert leaked not in filtered
    assert "[REDACTED]" in filtered


def test_포맷_인자도_마스킹된다() -> None:
    filtered = _filtered("호출 %s 완료", "sk-abcdefghijklmnopqrst")

    assert "sk-abcdefghijklmnopqrst" not in filtered


def test_긴_메시지_절삭() -> None:
    filtered = _filtered("가" * 3000)

    assert len(filtered) < 3000
    assert "truncated" in filtered


# --- 기동 ---


def test_health_엔드포인트(monkeypatch: pytest.MonkeyPatch) -> None:
    async def _noop() -> None: ...

    monkeypatch.setattr("app.main.ensure_collection", _noop)

    with TestClient(app) as client:
        response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok"}
