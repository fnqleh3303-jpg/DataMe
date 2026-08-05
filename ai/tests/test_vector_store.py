"""벡터 저장소 검증. 실제 Qdrant·OpenAI 없이 동작한다."""

from datetime import UTC, datetime, timedelta
from typing import Any

import pytest
from qdrant_client import models

from app.analysis import vector_store
from app.analysis.embedding import Embedder, FakeEmbedder, OpenAIEmbedder
from app.analysis.models import Conversation, Message
from app.analysis.vector_store import (
    TYPE_STYLE,
    build_style_chunks,
    delete_chunks,
    fetch_representative_samples,
    replace_chunks,
    search_chunks,
)
from app.core.config import Settings
from app.core.exceptions import ProviderError, VectorStoreError
from app.infra.qdrant_client import (
    FIELD_IS_REPRESENTATIVE,
    FIELD_TEXT,
    FIELD_TYPE,
    FIELD_USER_ID,
)

BASE = datetime(2026, 7, 1, 10, 0, tzinfo=UTC)
OWNER = "민서"


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


def _conversation(entries: list[tuple[str, str]]) -> Conversation:
    return Conversation(
        owner_name=OWNER,
        messages=tuple(
            Message(sender, content, BASE + timedelta(minutes=i))
            for i, (sender, content) in enumerate(entries)
        ),
    )


class _StubQdrant:
    """upsert·delete·검색 호출을 기록하는 대역."""

    def __init__(self, *, error: Exception | None = None) -> None:
        self._error = error
        self.upserted: list[Any] = []
        self.deleted: list[Any] = []
        self.query_filters: list[Any] = []
        self.scroll_filters: list[Any] = []
        self.stored_texts: list[str] = []

    async def upsert(self, *, collection_name: str, points: list[Any]) -> None:
        if self._error:
            raise self._error
        self.upserted.extend(points)
        self.stored_texts.extend(p.payload[FIELD_TEXT] for p in points)

    async def delete(self, *, collection_name: str, points_selector: Any) -> None:
        if self._error:
            raise self._error
        self.deleted.append(points_selector)

    async def query_points(self, **kwargs: Any) -> Any:
        if self._error:
            raise self._error
        self.query_filters.append(kwargs["query_filter"])
        return _StubResponse([])

    async def scroll(self, **kwargs: Any) -> tuple[list[Any], None]:
        if self._error:
            raise self._error
        self.scroll_filters.append(kwargs["scroll_filter"])
        return [], None


class _StubResponse:
    def __init__(self, points: list[Any]) -> None:
        self.points = points


@pytest.fixture
def qdrant(monkeypatch: pytest.MonkeyPatch) -> _StubQdrant:
    stub = _StubQdrant()
    monkeypatch.setattr(vector_store, "get_qdrant", lambda: stub)
    return stub


@pytest.fixture(autouse=True)
def _settings(monkeypatch: pytest.MonkeyPatch) -> None:
    settings = Settings(
        _env_file=None, representative_sample_limit=3, embedding_batch_size=2
    )
    monkeypatch.setattr(vector_store, "get_settings", lambda: settings)


def _condition_values(filter_: models.Filter, key: str) -> list[Any]:
    return [
        c.match.value
        for c in (filter_.must or [])
        if isinstance(c, models.FieldCondition) and c.key == key
    ]


# --- 청크 구성 ---


def test_본인_발화만_저장한다() -> None:
    conversation = _conversation(
        [(OWNER, "내가 한 긴 발화입니다"), ("은하", "상대가 한 긴 발화입니다")]
    )

    texts = [chunk.text for chunk in build_style_chunks(conversation)]

    assert texts == ["내가 한 긴 발화입니다"]


def test_짧은_발화는_대표로_분류된다() -> None:
    conversation = _conversation([(OWNER, "오늘 날씨가 좋네요"), (OWNER, "ㅇㅇ")])

    chunks = {
        chunk.text: chunk.is_representative
        for chunk in build_style_chunks(conversation)
    }

    assert chunks["오늘 날씨가 좋네요"] is False
    assert chunks["ㅇㅇ"] is True


def test_짧은_발화는_중복_제거된다() -> None:
    conversation = _conversation([(OWNER, "ㅇㅇ")] * 5)

    chunks = build_style_chunks(conversation)

    assert len(chunks) == 1
    assert chunks[0].text == "ㅇㅇ"


def test_대표_샘플은_빈도_상위로_제한된다() -> None:
    """representative_sample_limit 을 3 으로 고정했다."""
    entries = (
        [(OWNER, "ㅇㅇ")] * 5
        + [(OWNER, "ㅋㅋ")] * 4
        + [(OWNER, "ㅇㅋ")] * 3
        + [(OWNER, "ㄱㄱ")] * 2
        + [(OWNER, "ㅎㅎ")] * 1
    )

    texts = [chunk.text for chunk in build_style_chunks(_conversation(entries))]

    assert texts == ["ㅇㅇ", "ㅋㅋ", "ㅇㅋ"]


def test_빈_발화는_제외된다() -> None:
    conversation = _conversation([(OWNER, "   "), (OWNER, "")])

    assert build_style_chunks(conversation) == []


def test_청크_타입은_style() -> None:
    conversation = _conversation([(OWNER, "충분히 긴 발화입니다")])

    assert build_style_chunks(conversation)[0].chunk_type == TYPE_STYLE


# --- 저장 ---


@pytest.mark.anyio
async def test_저장_전_기존_벡터를_지운다(qdrant: _StubQdrant) -> None:
    conversation = _conversation([(OWNER, "충분히 긴 발화입니다")])

    await replace_chunks(
        build_style_chunks(conversation),
        user_id=77,
        relation_id=3,
        embedder=FakeEmbedder(),
    )

    assert len(qdrant.deleted) == 1
    assert _condition_values(qdrant.deleted[0], FIELD_USER_ID) == [77]


@pytest.mark.anyio
async def test_payload_구성(qdrant: _StubQdrant) -> None:
    conversation = _conversation([(OWNER, "충분히 긴 발화입니다")])

    await replace_chunks(
        build_style_chunks(conversation),
        user_id=77,
        relation_id=3,
        embedder=FakeEmbedder(),
    )

    payload = qdrant.upserted[0].payload

    assert payload[FIELD_USER_ID] == 77
    assert payload[FIELD_TYPE] == TYPE_STYLE
    assert payload[FIELD_TEXT] == "충분히 긴 발화입니다"
    assert payload[FIELD_IS_REPRESENTATIVE] is False
    assert payload["createdAt"].startswith("2026-07-01")


@pytest.mark.anyio
async def test_배치로_나눠_저장한다(qdrant: _StubQdrant) -> None:
    """embedding_batch_size 를 2 로 고정했으므로 5 개는 3 회에 나뉜다."""
    conversation = _conversation([(OWNER, f"충분히 긴 발화 {i}") for i in range(5)])

    count = await replace_chunks(
        build_style_chunks(conversation),
        user_id=77,
        relation_id=3,
        embedder=FakeEmbedder(),
    )

    assert count == 5
    assert len(qdrant.upserted) == 5


@pytest.mark.anyio
async def test_빈_청크는_저장하지_않는다(qdrant: _StubQdrant) -> None:
    count = await replace_chunks([], user_id=77, relation_id=3, embedder=FakeEmbedder())

    assert count == 0
    assert qdrant.upserted == []
    assert len(qdrant.deleted) == 1  # 삭제는 수행한다


@pytest.mark.anyio
async def test_임베딩_실패는_전파된다(qdrant: _StubQdrant) -> None:
    conversation = _conversation([(OWNER, "충분히 긴 발화입니다")])

    with pytest.raises(ProviderError):
        await replace_chunks(
            build_style_chunks(conversation),
            user_id=77,
            relation_id=3,
            embedder=FakeEmbedder(error=ProviderError()),
        )


@pytest.mark.anyio
async def test_저장_실패는_vector_store_error(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(
        vector_store, "get_qdrant", lambda: _StubQdrant(error=RuntimeError("장애"))
    )
    conversation = _conversation([(OWNER, "충분히 긴 발화입니다")])

    with pytest.raises(VectorStoreError):
        await replace_chunks(
            build_style_chunks(conversation),
            user_id=77,
            relation_id=3,
            embedder=FakeEmbedder(),
        )


# --- 검색 ---


@pytest.mark.anyio
async def test_검색은_user_id_로_격리된다(qdrant: _StubQdrant) -> None:
    await search_chunks("질문", user_id=77, embedder=FakeEmbedder())

    assert _condition_values(qdrant.query_filters[0], FIELD_USER_ID) == [77]


@pytest.mark.anyio
async def test_대표_샘플은_검색에서_제외된다(qdrant: _StubQdrant) -> None:
    await search_chunks("질문", user_id=77, embedder=FakeEmbedder())

    assert _condition_values(qdrant.query_filters[0], FIELD_IS_REPRESENTATIVE) == [
        False
    ]


@pytest.mark.anyio
async def test_타입_필터(qdrant: _StubQdrant) -> None:
    await search_chunks(
        "질문", user_id=77, embedder=FakeEmbedder(), chunk_type=TYPE_STYLE
    )

    assert _condition_values(qdrant.query_filters[0], FIELD_TYPE) == [TYPE_STYLE]


@pytest.mark.anyio
async def test_대표_샘플_조회는_representative만(qdrant: _StubQdrant) -> None:
    await fetch_representative_samples(user_id=77)

    assert _condition_values(qdrant.scroll_filters[0], FIELD_IS_REPRESENTATIVE) == [
        True
    ]
    assert _condition_values(qdrant.scroll_filters[0], FIELD_USER_ID) == [77]


@pytest.mark.anyio
async def test_user_id_없이는_호출할_수_없다() -> None:
    with pytest.raises(TypeError):
        await search_chunks("질문", embedder=FakeEmbedder())  # type: ignore[call-arg]

    with pytest.raises(TypeError):
        await delete_chunks()  # type: ignore[call-arg]


@pytest.mark.anyio
async def test_검색_실패는_vector_store_error(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(
        vector_store, "get_qdrant", lambda: _StubQdrant(error=RuntimeError("장애"))
    )

    with pytest.raises(VectorStoreError):
        await search_chunks("질문", user_id=77, embedder=FakeEmbedder())


# --- 임베더 ---


def test_두_구현체가_동일_인터페이스를_따른다() -> None:
    assert issubclass(FakeEmbedder, Embedder)
    assert issubclass(OpenAIEmbedder, Embedder)


@pytest.mark.anyio
async def test_임베딩은_입력_순서와_대응한다() -> None:
    embedder = FakeEmbedder(dimension=4)

    vectors = await embedder.embed(["첫째", "둘째", "셋째"])

    assert len(vectors) == 3
    assert all(len(v) == 4 for v in vectors)
    assert embedder.calls == [["첫째", "둘째", "셋째"]]
