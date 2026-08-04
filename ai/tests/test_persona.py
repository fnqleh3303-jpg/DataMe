"""친구 AI 검색 검증. 실제 Qdrant 없이 동작한다."""

import json
from pathlib import Path
from typing import Any

import pytest

from app.analysis.embedding import FakeEmbedder
from app.analysis.vector_store import SearchHit
from app.api import persona
from app.api.persona import PersonaContext, retrieve
from app.core.exceptions import VectorStoreError
from app.schemas.persona import PersonaChatMessageRequest

FIXTURES_DIR = Path(__file__).resolve().parent / "fixtures"


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


def _request() -> PersonaChatMessageRequest:
    path = FIXTURES_DIR / "persona-chat-message.request.valid.json"
    return PersonaChatMessageRequest.model_validate(
        json.loads(path.read_text(encoding="utf-8"))
    )


class _Recorder:
    """검색 호출을 기록하고 지정한 결과를 돌려준다."""

    def __init__(self, *, error: Exception | None = None) -> None:
        self._error = error
        self.searches: list[dict[str, Any]] = []
        self.representative_calls: list[dict[str, Any]] = []

    async def search_chunks(self, query: str, **kwargs: Any) -> list[SearchHit]:
        if self._error:
            raise self._error
        self.searches.append({"query": query, **kwargs})
        return [
            SearchHit(
                text=f"{kwargs['chunk_type']} 결과",
                created_at="2025-03-01T00:00:00+09:00",
                relation_id=2,
            )
        ]

    async def fetch_representative_samples(self, **kwargs: Any) -> list[str]:
        if self._error:
            raise self._error
        self.representative_calls.append(kwargs)
        return ["ㅇㅇ"]


@pytest.fixture
def recorder(monkeypatch: pytest.MonkeyPatch) -> _Recorder:
    rec = _Recorder()
    monkeypatch.setattr(persona, "search_chunks", rec.search_chunks)
    monkeypatch.setattr(
        persona, "fetch_representative_samples", rec.fetch_representative_samples
    )
    return rec


# --- 검색 대상 ---


@pytest.mark.anyio
async def test_주인의_데이터를_조회한다(recorder: _Recorder) -> None:
    """방문자가 아니라 페르소나 주인의 벡터를 찾는다."""
    request = _request()

    await retrieve(request, FakeEmbedder())

    assert all(call["user_id"] == request.owner_id for call in recorder.searches)
    assert recorder.representative_calls[0]["user_id"] == request.owner_id


@pytest.mark.anyio
async def test_공개된_관계로만_검색한다(recorder: _Recorder) -> None:
    """공개 범위 밖 데이터를 쓰면 주인의 공개 설정이 무력화된다."""
    request = _request()

    await retrieve(request, FakeEmbedder())

    for call in recorder.searches:
        assert call["relation_ids"] == request.relation_ids
    assert recorder.representative_calls[0]["relation_ids"] == request.relation_ids


@pytest.mark.anyio
async def test_지식과_말투를_모두_검색한다(recorder: _Recorder) -> None:
    from app.analysis.vector_store import TYPE_KNOWLEDGE, TYPE_STYLE

    await retrieve(_request(), FakeEmbedder())

    assert [call["chunk_type"] for call in recorder.searches] == [
        TYPE_KNOWLEDGE,
        TYPE_STYLE,
    ]


@pytest.mark.anyio
async def test_검색_개수는_상수를_쓴다(recorder: _Recorder) -> None:
    await retrieve(_request(), FakeEmbedder())

    assert recorder.searches[0]["top_k"] == persona._KNOWLEDGE_SEARCH_LIMIT
    assert recorder.searches[1]["top_k"] == persona._STYLE_SEARCH_LIMIT


# --- 결과 구성 ---


@pytest.mark.anyio
async def test_관계명이_함께_반환된다(recorder: _Recorder) -> None:
    """어느 관계에서 나온 사실인지 알아야 톤을 맞출 수 있다."""
    context = await retrieve(_request(), FakeEmbedder())

    assert context.knowledge[0].relation == "친구"
    assert context.style[0].relation == "친구"


@pytest.mark.anyio
async def test_지식에_시점이_붙는다(recorder: _Recorder) -> None:
    context = await retrieve(_request(), FakeEmbedder())

    assert context.knowledge[0].period == "2025-03"


@pytest.mark.anyio
async def test_대표_샘플을_조회한다(recorder: _Recorder) -> None:
    context = await retrieve(_request(), FakeEmbedder())

    assert context.representative == ("ㅇㅇ",)


# --- 실패 처리 ---


@pytest.mark.anyio
async def test_검색_실패해도_빈_컨텍스트로_진행한다(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    rec = _Recorder(error=VectorStoreError())
    monkeypatch.setattr(persona, "search_chunks", rec.search_chunks)
    monkeypatch.setattr(
        persona, "fetch_representative_samples", rec.fetch_representative_samples
    )

    context = await retrieve(_request(), FakeEmbedder())

    assert context == PersonaContext()