"""친구 AI 대화 라우터.

방문자가 페르소나 주인에게 말을 거는 구조라 거울자아와 조회 대상이 다르다.
ownerId 로 검색하고 relationIds 로 접근 범위를 제한한다.

공개 범위 밖 데이터는 사용하지 않는다. 검색 결과가 없어도 필터를 풀지
않는다. 필터를 풀면 비공개 관계에서 나온 지식이 제3자에게 노출되어
주인의 공개 설정이 무력화되기 때문이다.
"""

import logging
from dataclasses import dataclass
from typing import Final

from app.analysis.embedding import Embedder
from app.analysis.vector_store import (
    TYPE_KNOWLEDGE,
    TYPE_STYLE,
    fetch_representative_samples,
    search_chunks,
)
from app.core.exceptions import AIServiceError
from app.schemas.persona import PersonaChatMessageRequest, relation_name

logger = logging.getLogger(__name__)

_KNOWLEDGE_SEARCH_LIMIT: Final = 5
_STYLE_SEARCH_LIMIT: Final = 3
_REPRESENTATIVE_LIMIT: Final = 3


@dataclass(frozen=True)
class PersonaKnowledge:
    """검색된 지식 한 건.

    관계명을 함께 둔다. 어느 관계에서 나온 사실인지 알아야 방문자가 밝힌
    관계에 맞는지 판단할 수 있다.
    """

    text: str
    period: str
    relation: str


@dataclass(frozen=True)
class PersonaStyle:
    """검색된 말투 한 건."""

    text: str
    relation: str


@dataclass(frozen=True)
class PersonaContext:
    """검색으로 모은 응답 재료."""

    knowledge: tuple[PersonaKnowledge, ...] = ()
    style: tuple[PersonaStyle, ...] = ()
    representative: tuple[str, ...] = ()


async def retrieve(
    request: PersonaChatMessageRequest, embedder: Embedder
) -> PersonaContext:
    """공개된 관계 범위 안에서 지식과 말투를 모은다.

    검색에 실패해도 예외를 올리지 않는다. 컨텍스트가 없다고 대화를 끊으면
    사용자 입장에서는 서비스가 멈춘 것과 같다.
    """
    owner_id = request.owner_id
    relation_ids = request.relation_ids

    try:
        knowledge = await search_chunks(
            request.question,
            user_id=owner_id,
            embedder=embedder,
            relation_ids=relation_ids,
            chunk_type=TYPE_KNOWLEDGE,
            top_k=_KNOWLEDGE_SEARCH_LIMIT,
        )
        style = await search_chunks(
            request.question,
            user_id=owner_id,
            embedder=embedder,
            relation_ids=relation_ids,
            chunk_type=TYPE_STYLE,
            top_k=_STYLE_SEARCH_LIMIT,
        )
        representative = await fetch_representative_samples(
            user_id=owner_id,
            relation_ids=relation_ids,
            limit=_REPRESENTATIVE_LIMIT,
        )
    except AIServiceError as e:
        logger.warning("컨텍스트 검색을 건너뜁니다: %s", type(e).__name__)
        return PersonaContext()

    return PersonaContext(
        knowledge=tuple(
            PersonaKnowledge(
                text=hit.text,
                period=hit.created_at[:7],
                relation=relation_name(hit.relation_id),
            )
            for hit in knowledge
        ),
        style=tuple(
            PersonaStyle(text=hit.text, relation=relation_name(hit.relation_id))
            for hit in style
        ),
        representative=tuple(representative),
    )