"""FastAPI 의존성.

provider 는 여기서만 생성한다. 라우터가 구현체를 직접 만들면 테스트에서
교체할 수 없기 때문이다. 테스트는 app.dependency_overrides 로 fake 를 주입한다.
"""

from functools import lru_cache

from app.providers.base import LLMProvider
from app.providers.openai_provider import OpenAIProvider


@lru_cache
def _provider() -> LLMProvider:
    """provider 싱글턴. 요청마다 클라이언트를 새로 만들지 않는다."""
    return OpenAIProvider()


def get_provider() -> LLMProvider:
    """라우터에 주입할 provider 를 반환한다."""
    return _provider()