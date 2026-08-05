"""벡터 저장소.

본인 발화를 임베딩해 Qdrant 에 저장하고, RAG 검색을 제공한다.

짧은 발화(예: "ㅇㅇ", "ㅋㅋ")는 벡터 검색으로는 어떤 질문에도 걸리지 않지만
그 사람의 말투를 대표하는 경우가 많다. 그래서 저장은 하되 검색 대상에서는
제외하고, 대표 샘플 조회로만 사용한다.

모든 검색·삭제는 user_id 를 필수 인자로 받는다. 단일 컬렉션에 전체 사용자
데이터가 들어가므로 필터 누락이 곧 타인 데이터 노출이기 때문이다.
"""

import logging
import uuid
from dataclasses import dataclass
from datetime import datetime
from typing import Final

from qdrant_client import models

from app.analysis.embedding import Embedder
from app.analysis.masking import mask
from app.analysis.models import Conversation
from app.core.config import get_settings
from app.core.exceptions import VectorStoreError
from app.infra.qdrant_client import (
    FIELD_CREATED_AT,
    FIELD_IS_REPRESENTATIVE,
    FIELD_RELATION_ID,
    FIELD_TEXT,
    FIELD_TYPE,
    FIELD_USER_ID,
    get_qdrant,
    owner_filter,
)

logger = logging.getLogger(__name__)

TYPE_STYLE: Final = "style"
TYPE_KNOWLEDGE: Final = "knowledge"

# 이보다 짧은 발화는 검색 대상에서 제외하고 대표 샘플로만 쓴다
_MIN_SEARCHABLE_LENGTH: Final = 5


@dataclass(frozen=True)
class Chunk:
    """저장 단위. 발화 하나 또는 추출된 지식 문장 하나에 대응한다."""

    text: str
    chunk_type: str
    created_at: datetime
    is_representative: bool = False


@dataclass(frozen=True)
class SearchHit:
    """검색 결과 한 건."""

    text: str
    created_at: str
    relation_id: int


def build_style_chunks(conversation: Conversation) -> list[Chunk]:
    """본인 발화에서 말투 청크를 만든다.

    짧은 발화는 형태별로 중복을 제거한 뒤 빈도 상위만 대표로 남긴다.
    "ㅇㅇ" 이 300 번 나왔다고 300 개를 대표로 둘 필요는 없기 때문이다.
    """
    limit = get_settings().representative_sample_limit

    long_chunks: list[Chunk] = []
    short_first_seen: dict[str, datetime] = {}
    short_counts: dict[str, int] = {}

    for message in conversation.own_messages:
        text = mask(message.content).strip()

        if not text:
            continue

        if len(text) >= _MIN_SEARCHABLE_LENGTH:
            long_chunks.append(
                Chunk(text=text, chunk_type=TYPE_STYLE, created_at=message.sent_at)
            )
            continue

        short_counts[text] = short_counts.get(text, 0) + 1
        short_first_seen.setdefault(text, message.sent_at)

    frequent = sorted(short_counts.items(), key=lambda item: (-item[1], item[0]))
    short_chunks = [
        Chunk(
            text=text,
            chunk_type=TYPE_STYLE,
            created_at=short_first_seen[text],
            is_representative=True,
        )
        for text, _ in frequent[:limit]
    ]

    return long_chunks + short_chunks


def build_knowledge_chunks(
    facts: list[tuple[str, datetime]],
) -> list[Chunk]:
    """지식 문장을 청크로 만든다.

    말투 청크와 달리 길이로 거르지 않는다. 짧아도 사실을 담고 있으면
    검색 대상이어야 하기 때문이다.
    """
    return [
        Chunk(text=text, chunk_type=TYPE_KNOWLEDGE, created_at=period)
        for fact, period in facts
        if (text := fact.strip())
    ]


async def replace_chunks(
    chunks: list[Chunk],
    *,
    user_id: int,
    relation_id: int,
    embedder: Embedder,
) -> int:
    """기존 벡터를 지우고 새로 저장한다.

    재분석 시 이전 결과가 남아 있으면 같은 발화가 중복 검색되므로
    저장 전에 해당 사용자·관계의 벡터를 모두 제거한다.

    Returns:
        저장한 청크 수.
    """
    await delete_chunks(user_id=user_id, relation_id=relation_id)

    if not chunks:
        return 0

    vectors = await embedder.embed([chunk.text for chunk in chunks])

    if len(vectors) != len(chunks):
        logger.error("임베딩 수가 청크 수와 다릅니다")
        raise VectorStoreError()

    points = [
        models.PointStruct(
            id=str(uuid.uuid4()),
            vector=vector,
            payload={
                FIELD_USER_ID: user_id,
                FIELD_RELATION_ID: relation_id,
                FIELD_TYPE: chunk.chunk_type,
                FIELD_TEXT: chunk.text,
                FIELD_IS_REPRESENTATIVE: chunk.is_representative,
                FIELD_CREATED_AT: chunk.created_at.isoformat(),
            },
        )
        for chunk, vector in zip(chunks, vectors, strict=True)
    ]

    settings = get_settings()
    batch_size = settings.embedding_batch_size

    try:
        for start in range(0, len(points), batch_size):
            await get_qdrant().upsert(
                collection_name=settings.qdrant_collection,
                points=points[start : start + batch_size],
            )
    except Exception as e:
        logger.error("벡터 저장에 실패했습니다: userId=%s", user_id)
        raise VectorStoreError() from e

    return len(points)


async def delete_chunks(*, user_id: int, relation_id: int | None = None) -> None:
    """사용자의 벡터를 삭제한다. relation_id 를 생략하면 전체를 지운다."""
    try:
        await get_qdrant().delete(
            collection_name=get_settings().qdrant_collection,
            points_selector=owner_filter(user_id=user_id, relation_id=relation_id),
        )
    except Exception as e:
        logger.error("벡터 삭제에 실패했습니다: userId=%s", user_id)
        raise VectorStoreError() from e


async def search_chunks(
    query: str,
    *,
    user_id: int,
    embedder: Embedder,
    relation_id: int | None = None,
    relation_ids: list[int] | None = None,
    chunk_type: str | None = None,
    top_k: int = 5,
) -> list[SearchHit]:
    """질문과 유사한 청크를 찾는다.

    대표 샘플로만 쓰이는 짧은 발화는 검색 대상에서 제외한다.
    """
    vectors = await embedder.embed([query])
    conditions = list(
        (
            owner_filter(
                user_id=user_id, relation_id=relation_id, relation_ids=relation_ids
            ).must
        )
        or []
    )

    if chunk_type is not None:
        conditions.append(
            models.FieldCondition(
                key=FIELD_TYPE, match=models.MatchValue(value=chunk_type)
            )
        )

    conditions.append(
        models.FieldCondition(
            key=FIELD_IS_REPRESENTATIVE, match=models.MatchValue(value=False)
        )
    )

    try:
        response = await get_qdrant().query_points(
            collection_name=get_settings().qdrant_collection,
            query=vectors[0],
            query_filter=models.Filter(must=conditions),
            limit=top_k,
            with_payload=True,
        )
    except Exception as e:
        logger.error("벡터 검색에 실패했습니다: userId=%s", user_id)
        raise VectorStoreError() from e

    return [
        SearchHit(
            text=point.payload[FIELD_TEXT],
            created_at=point.payload.get(FIELD_CREATED_AT, ""),
            relation_id=point.payload.get(FIELD_RELATION_ID, 0),
        )
        for point in response.points
        if point.payload
    ]


async def fetch_representative_samples(
    *,
    user_id: int,
    relation_id: int | None = None,
    relation_ids: list[int] | None = None,
    limit: int | None = None,
) -> list[str]:
    """대표 말투 샘플을 조회한다.

    벡터 유사도가 아니라 필터만으로 가져오므로 질문과 무관하게 항상
    같은 결과가 나온다. 그 사람이 자주 쓰는 짧은 응답을 프롬프트에
    포함시키기 위한 것이다.
    """
    conditions = list(
        owner_filter(
            user_id=user_id, relation_id=relation_id, relation_ids=relation_ids
        ).must
        or []
    )
    conditions.append(
        models.FieldCondition(
            key=FIELD_IS_REPRESENTATIVE, match=models.MatchValue(value=True)
        )
    )

    settings = get_settings()

    try:
        points, _ = await get_qdrant().scroll(
            collection_name=settings.qdrant_collection,
            scroll_filter=models.Filter(must=conditions),
            limit=limit or settings.representative_sample_limit,
            with_payload=True,
            with_vectors=False,
        )
    except Exception as e:
        logger.error("대표 샘플 조회에 실패했습니다: userId=%s", user_id)
        raise VectorStoreError() from e

    return [point.payload[FIELD_TEXT] for point in points if point.payload]
