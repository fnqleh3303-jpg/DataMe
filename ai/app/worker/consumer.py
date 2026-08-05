"""분석 큐 컨슈머.

BLMOVE 로 pending 에서 꺼내는 동시에 processing 에 기록한다. 단순히 꺼내기만
하면 워커가 중간에 죽었을 때 그 작업이 흔적 없이 사라지기 때문이다.

processing 에 남은 항목은 워커가 처리 도중 종료됐다는 뜻이다. 자동으로
재투입하지 않고 FAILED 로 정리한다. 특정 입력이 워커를 죽이는 경우 재투입은
무한 반복이 되며, 사용자는 화면에서 재시도를 선택할 수 있기 때문이다.
"""

import asyncio
import logging
from typing import Final

from pydantic import ValidationError
from redis.exceptions import RedisError

from app.analysis.kakao_parser import KakaoChatParser
from app.analysis.parser import ChatParser
from app.core.exceptions import AIServiceError
from app.infra.callback_client import send_status
from app.infra.redis_client import QUEUE_PENDING, QUEUE_PROCESSING, get_redis
from app.schemas.analysis import (
    AnalysisErrorCode,
    AnalysisQueueMessage,
    AnalysisStatus,
    AnalysisStatusCallback,
)
from app.worker import pipeline

logger = logging.getLogger(__name__)

# BLMOVE 대기 시간. 0 이면 무한 대기라 종료 신호를 받지 못한다
_BLOCK_TIMEOUT: Final = 5

# 큐 장애가 이어질 때 재시도 간격
_ERROR_BACKOFF: Final = 5.0


async def recover_orphans() -> int:
    """이전 실행에서 남은 processing 항목을 FAILED 로 정리한다.

    Returns:
        정리한 항목 수.
    """
    redis = get_redis()

    try:
        raw_items = await redis.lrange(QUEUE_PROCESSING, 0, -1)
    except RedisError:
        logger.error("processing 큐 조회에 실패했습니다")
        return 0

    for raw in raw_items:
        job_id = _extract_job_id(raw)

        if job_id is not None:
            await _notify_orphan_failure(job_id)

        try:
            await redis.lrem(QUEUE_PROCESSING, 1, raw)
        except RedisError:
            logger.error("processing 항목 제거에 실패했습니다")

    if raw_items:
        logger.warning("이전 실행의 잔여 작업 %d건을 정리했습니다", len(raw_items))

    return len(raw_items)


def _extract_job_id(raw: str) -> int | None:
    try:
        return AnalysisQueueMessage.model_validate_json(raw).job_id
    except ValidationError:
        logger.error("큐 메시지를 해석할 수 없습니다")
        return None


async def _notify_orphan_failure(job_id: int) -> None:
    try:
        await send_status(
            AnalysisStatusCallback(
                job_id=job_id,
                status=AnalysisStatus.FAILED,
                progress=0,
                error_code=AnalysisErrorCode.INTERNAL_ERROR,
                error_message="처리 중 서버가 종료되어 작업이 중단되었습니다",
            )
        )
    except AIServiceError:
        logger.error("잔여 작업 FAILED 콜백에 실패했습니다: jobId=%s", job_id)


async def consume_once(*, parser: ChatParser) -> bool:
    """큐에서 한 건을 꺼내 처리한다.

    Returns:
        처리한 작업이 있으면 True, 대기 시간 내에 없었으면 False.
    """
    redis = get_redis()

    raw = await redis.blmove(
        QUEUE_PENDING,
        QUEUE_PROCESSING,
        timeout=_BLOCK_TIMEOUT,
        src="RIGHT",
        dest="LEFT",
    )

    if raw is None:
        return False

    try:
        message = AnalysisQueueMessage.model_validate_json(raw)
    except ValidationError:
        logger.error("큐 메시지를 해석할 수 없어 폐기합니다")
        await _remove_from_processing(raw)
        return True

    try:
        await pipeline.run(message, parser=parser)
    except AIServiceError:
        # FAILED 콜백은 pipeline 이 이미 보냈다
        pass
    except Exception:
        logger.exception("작업 처리 중 예기치 못한 오류: jobId=%s", message.job_id)
    finally:
        await _remove_from_processing(raw)

    return True


async def _remove_from_processing(raw: str) -> None:
    try:
        await get_redis().lrem(QUEUE_PROCESSING, 1, raw)
    except RedisError:
        logger.error("processing 항목 제거에 실패했습니다")


async def run_forever(*, parser: ChatParser | None = None) -> None:
    """큐를 계속 소비한다. 취소될 때까지 종료하지 않는다.

    parser 는 테스트에서 교체하기 위한 것이므로 기본값은 실제 파서여야 한다.
    fake 를 기본값으로 두면 배선을 잊어도 아무것도 깨지지 않는다. 타입 체크와
    테스트를 모두 통과한 채, 워커를 켜는 순간부터 전건이 파싱 실패로 끝난다.
    """
    active_parser = parser or KakaoChatParser()

    await recover_orphans()
    logger.info("분석 워커를 시작했습니다")

    while True:
        try:
            await consume_once(parser=active_parser)
        except asyncio.CancelledError:
            logger.info("분석 워커를 종료합니다")
            raise
        except RedisError:
            logger.error(
                "큐 연결에 실패했습니다. %.0f초 후 재시도합니다", _ERROR_BACKOFF
            )
            await asyncio.sleep(_ERROR_BACKOFF)
        except Exception:
            logger.exception("워커 루프에서 예기치 못한 오류")
            await asyncio.sleep(_ERROR_BACKOFF)
