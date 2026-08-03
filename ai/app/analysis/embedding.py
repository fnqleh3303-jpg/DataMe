"""임베딩 생성.

발화를 배치로 묶어 OpenAI 임베딩 API 를 호출한다. 텍스트마다 벡터 하나가
1:1 로 대응하며, 배치는 네트워크 왕복을 줄이기 위한 호출 단위일 뿐
벡터가 합쳐지지 않는다.
"""

import logging
from abc import ABC, abstractmethod

from openai import AsyncOpenAI

from app.core.config import get_settings
from app.core.exceptions import AIServiceError, ProviderError
from app.providers.openai_provider import translate_error

logger = logging.getLogger(__name__)


class Embedder(ABC):
    """텍스트를 벡터로 변환한다."""

    @abstractmethod
    async def embed(self, texts: list[str]) -> list[list[float]]:
        """입력 순서와 같은 순서로 벡터를 반환한다.

        Raises:
            ProviderTimeoutError: 제한 시간 내 응답 미도착.
            ProviderRateLimitError: 요청 한도 초과.
            ProviderError: 그 밖의 임베딩 실패.
        """


class OpenAIEmbedder(Embedder):
    """OpenAI 임베딩 API 구현체."""

    def __init__(self, *, client: AsyncOpenAI | None = None) -> None:
        settings = get_settings()

        if client is None:
            if settings.openai_api_key is None:
                raise AIServiceError("OPENAI_API_KEY 가 설정되지 않았습니다")
            client = AsyncOpenAI(
                api_key=settings.openai_api_key.get_secret_value(),
                base_url=settings.openai_base_url,
                timeout=settings.request_timeout_seconds,
                max_retries=0,
            )

        self._client = client
        self._model = settings.embedding_model
        self._batch_size = settings.embedding_batch_size
        self._dimension = settings.embedding_dimension

    async def embed(self, texts: list[str]) -> list[list[float]]:
        vectors: list[list[float]] = []

        for start in range(0, len(texts), self._batch_size):
            batch = texts[start : start + self._batch_size]
            vectors.extend(await self._embed_batch(batch))

        return vectors

    async def _embed_batch(self, batch: list[str]) -> list[list[float]]:
        try:
            response = await self._client.embeddings.create(
                model=self._model, input=batch
            )
        except Exception as e:
            raise translate_error(e) from e

        # API 는 순서를 보장하지만 명시적으로 정렬해 대응 관계를 확실히 한다
        items = sorted(response.data, key=lambda item: item.index)
        vectors = [item.embedding for item in items]

        if len(vectors) != len(batch):
            logger.error(
                "임베딩 개수가 입력과 다릅니다: 입력 %d, 응답 %d",
                len(batch),
                len(vectors),
            )
            raise ProviderError()

        if vectors and len(vectors[0]) != self._dimension:
            logger.error(
                "임베딩 차원이 설정과 다릅니다: 설정 %d, 응답 %d",
                self._dimension,
                len(vectors[0]),
            )
            raise ProviderError()

        return vectors


class FakeEmbedder(Embedder):
    """테스트용 임베더. 실제 API 를 호출하지 않는다."""

    def __init__(
        self, *, dimension: int = 1536, error: Exception | None = None
    ) -> None:
        self._dimension = dimension
        self._error = error
        self.calls: list[list[str]] = []

    async def embed(self, texts: list[str]) -> list[list[float]]:
        self.calls.append(list(texts))

        if self._error is not None:
            raise self._error

        # 텍스트마다 다른 벡터를 만들어 검색 결과가 구분되게 한다
        return [
            [float((hash(text) % 1000) / 1000)] * self._dimension for text in texts
        ]