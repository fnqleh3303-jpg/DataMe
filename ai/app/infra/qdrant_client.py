"""Qdrant 연결과 컬렉션 관리.

단일 컬렉션에 모든 사용자의 청크를 저장하고 payload 필터로 격리한다.
검색·삭제는 반드시 userId 필터를 포함해야 하며, 이를 강제하기 위해
클라이언트를 직접 노출하지 않고 이 모듈의 함수를 통해서만 접근한다.
"""

import logging
from functools import lru_cache
from typing import Final

from qdrant_client import AsyncQdrantClient, models

from app.core.config import get_settings
from app.core.exceptions import VectorStoreError

logger = logging.getLogger(__name__)

# payload 필드명
FIELD_USER_ID: Final = "userId"
FIELD_RELATION_ID: Final = "relationId"
FIELD_TYPE: Final = "type"
FIELD_TEXT: Final = "text"
FIELD_IS_REPRESENTATIVE: Final = "isRepresentative"
FIELD_CREATED_AT: Final = "createdAt"

# 인덱스를 생성할 필터 대상 필드
_INDEXED_FIELDS: Final[tuple[tuple[str, models.PayloadSchemaType], ...]] = (
    (FIELD_USER_ID, models.PayloadSchemaType.INTEGER),
    (FIELD_RELATION_ID, models.PayloadSchemaType.INTEGER),
    (FIELD_TYPE, models.PayloadSchemaType.KEYWORD),
)


@lru_cache
def get_qdrant() -> AsyncQdrantClient:
    """Qdrant 클라이언트 싱글턴."""
    settings = get_settings()
    api_key = settings.qdrant_api_key

    return AsyncQdrantClient(
        url=settings.qdrant_url,
        api_key=api_key.get_secret_value() if api_key else None,
    )


async def ensure_collection() -> None:
    """컬렉션과 payload 인덱스를 준비한다. 이미 있으면 아무것도 하지 않는다."""
    settings = get_settings()
    client = get_qdrant()
    name = settings.qdrant_collection

    try:
        if not await client.collection_exists(name):
            await client.create_collection(
                collection_name=name,
                vectors_config=models.VectorParams(
                    size=settings.embedding_dimension,
                    distance=models.Distance.COSINE,
                ),
            )
            logger.info("Qdrant 컬렉션을 생성했습니다: %s", name)

        for field, schema in _INDEXED_FIELDS:
            # 이미 존재하는 인덱스에 대한 요청은 Qdrant 가 무시한다
            await client.create_payload_index(
                collection_name=name,
                field_name=field,
                field_schema=schema,
            )
    except Exception as e:
        logger.error("Qdrant 컬렉션 준비에 실패했습니다")
        raise VectorStoreError() from e


def owner_filter(
    *,
    user_id: int,
    relation_id: int | None = None,
    relation_ids: list[int] | None = None,
) -> models.Filter:
    """사용자 격리 필터. user_id 는 생략할 수 없다.

    relation_ids 는 여러 관계를 OR 로 묶는다. 친구 AI 가 공개된 관계
    목록으로 접근 범위를 제한할 때 쓴다.
    """
    conditions: list[models.Condition] = [
        models.FieldCondition(
            key=FIELD_USER_ID, match=models.MatchValue(value=user_id)
        )
    ]

    if relation_id is not None:
        conditions.append(
            models.FieldCondition(
                key=FIELD_RELATION_ID, match=models.MatchValue(value=relation_id)
            )
        )
    elif relation_ids:
        conditions.append(
            models.FieldCondition(
                key=FIELD_RELATION_ID, match=models.MatchAny(any=relation_ids)
            )
        )

    return models.Filter(must=conditions)