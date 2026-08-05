"""Redis 연결과 분석 큐 상수.

큐 이름은 BE 와 합의된 값이다. 워커는 pending 에서 꺼내 processing 으로 옮기고,
처리가 끝나면 processing 에서 제거한다.
"""

import logging
from functools import lru_cache
from typing import Final

import redis.asyncio as redis
from redis.backoff import NoBackoff
from redis.exceptions import RedisError
from redis.retry import Retry

from app.core.config import get_settings
from app.core.exceptions import InfraError

logger = logging.getLogger(__name__)

QUEUE_PENDING: Final = "queue:analysis:pending"
QUEUE_PROCESSING: Final = "queue:analysis:processing"


@lru_cache
def get_redis() -> redis.Redis:
    """Redis 클라이언트 싱글턴. 연결 풀을 재사용한다."""
    settings = get_settings()
    password = settings.redis_password

    return redis.Redis(
        host=settings.redis_host,
        port=settings.redis_port,
        password=password.get_secret_value() if password else None,
        db=settings.redis_db,
        decode_responses=True,
        socket_connect_timeout=settings.request_timeout_seconds,
        socket_timeout=settings.request_timeout_seconds,
        retry=Retry(NoBackoff(), 0),
    )


async def ping() -> None:
    """연결을 확인한다. 실패 시 InfraError 를 발생시킨다."""
    try:
        await get_redis().ping()
    except RedisError as e:
        logger.error("Redis 연결에 실패했습니다")
        raise InfraError() from e
