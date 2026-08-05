"""FastAPI 의존성.

provider 는 여기서만 생성한다. 라우터가 구현체를 직접 만들면 테스트에서
교체할 수 없기 때문이다. 테스트는 app.dependency_overrides 로 fake 를 주입한다.
"""

import logging
import secrets
from functools import lru_cache
from typing import Annotated

from fastapi import Depends
from fastapi.security import APIKeyHeader

from app.analysis.embedding import Embedder, OpenAIEmbedder
from app.core.config import get_settings
from app.core.exceptions import UnauthorizedError
from app.providers.base import LLMProvider
from app.providers.gemini_provider import GeminiProvider
from app.providers.openai_provider import OpenAIProvider

logger = logging.getLogger(__name__)

@lru_cache
def _summary_provider() -> LLMProvider:
    """요약용 provider 싱글턴.

    채팅과 달리 비스트리밍이라 Gemini 를 쓴다. 분석 파이프라인과 같은 조건이며,
    OpenAI 를 쓰는 이유였던 스트림 첫 조각 유실이 여기서는 발생하지 않는다.
    """
    return GeminiProvider()


def get_summary_provider() -> LLMProvider:
    """요약 라우터에 주입할 provider 를 반환한다."""
    return _summary_provider()

@lru_cache
def _provider() -> LLMProvider:
    """provider 싱글턴. 요청마다 클라이언트를 새로 만들지 않는다.

    채팅은 OpenAI 를 쓴다. Gemini 는 GMS 경유 시 스트림 첫 조각이 유실되어
    응답 첫머리가 잘려 보인다. 분석은 비스트리밍이라 Gemini 를 쓴다.
    """
    return OpenAIProvider()


def get_provider() -> LLMProvider:
    """라우터에 주입할 provider 를 반환한다."""
    return _provider()


# Swagger UI 에 인증 입력란을 노출한다. auto_error 를 끄고 직접 검증해
# 헤더 누락과 값 불일치를 같은 응답으로 처리한다
_api_key_header = APIKeyHeader(
    name="X-Internal-Api-Key",
    auto_error=False,
    description="BE-AI 내부 통신 인증 키",
)


def verify_internal_api_key(
    api_key: Annotated[str | None, Depends(_api_key_header)] = None,
) -> None:
    """BE-AI 내부 통신을 고정 키로 인증한다.

    헤더 누락과 값 불일치를 구분해 알리지 않는다. 구분하면 헤더 이름이
    맞았다는 정보를 주게 되기 때문이다. 로그에도 키 값을 남기지 않는다.
    """
    expected = get_settings().internal_api_key

    if expected is None:
        logger.error("INTERNAL_API_KEY 미설정으로 요청을 거부했습니다")
        raise UnauthorizedError()

    if api_key is None:
        logger.warning("내부 인증 실패")
        raise UnauthorizedError()

    # 상수 시간 비교로 타이밍 공격을 막는다
    if not secrets.compare_digest(
        api_key.encode("utf-8"), expected.get_secret_value().encode("utf-8")
    ):
        logger.warning("내부 인증 실패")
        raise UnauthorizedError()


@lru_cache
def _embedder() -> Embedder:
    """임베더 싱글턴."""
    return OpenAIEmbedder()


def get_embedder() -> Embedder:
    """라우터에 주입할 임베더를 반환한다."""
    return _embedder()
