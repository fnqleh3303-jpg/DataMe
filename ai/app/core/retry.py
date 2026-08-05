"""일시적 오류에 대한 재시도.

재전송하면 성공할 가능성이 있는 오류만 재시도한다. 계약 위반이나 인증
실패처럼 몇 번을 보내도 결과가 같은 오류는 즉시 전파한다.
"""

import asyncio
import logging
from collections.abc import Awaitable, Callable
from typing import Final

from app.core.exceptions import (
    AIServiceError,
    InfraError,
    ProviderRateLimitError,
    ProviderTimeoutError,
)

logger = logging.getLogger(__name__)

RETRYABLE: Final[tuple[type[AIServiceError], ...]] = (
    ProviderTimeoutError,
    ProviderRateLimitError,
    InfraError,
)


async def call_with_retry[ResultT](
    operation: Callable[[], Awaitable[ResultT]],
    *,
    max_retries: int,
    base_delay: float,
) -> ResultT:
    """일시적 오류에 한해 지수 백오프로 재시도한다.

    Args:
        operation: 재시도할 비동기 호출.
        max_retries: 최초 시도 이후 추가 시도 횟수.
        base_delay: 첫 대기 시간(초). 이후 2 배씩 늘어난다.

    Returns:
        operation 의 반환값.

    Raises:
        AIServiceError: 재시도 한도를 넘겼거나 재시도 대상이 아닌 오류.
    """
    attempt = 0
    while True:
        try:
            return await operation()
        except RETRYABLE:
            if attempt >= max_retries:
                raise
            delay = base_delay * (2**attempt)
            attempt += 1
            logger.warning("재시도 %d회차, %.1f초 대기", attempt, delay)
            await asyncio.sleep(delay)
