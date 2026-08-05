"""BE 콜백 발신.

분석 진행 상태와 결과를 BE 로 전달한다. 일시적 오류는 재전송하면 성공할 수
있으므로 재시도하지만, 4xx 는 몇 번을 보내도 결과가 같으므로 즉시 실패한다.

상태 콜백과 결과 콜백은 실패 시 대응이 다르다. 상태는 진행률 표시용이라
한 번 놓쳐도 다음 콜백으로 갱신되지만, 결과는 대체할 기회가 없다.
"""

import logging

import httpx

from app.core.config import get_settings
from app.core.exceptions import AIServiceError, InfraError
from app.core.retry import call_with_retry
from app.schemas.analysis import AnalysisResultCallback, AnalysisStatusCallback

logger = logging.getLogger(__name__)

_SUCCESS_STATUS = 204


class CallbackRejectedError(AIServiceError):
    """BE 가 콜백을 거부했다. 재전송해도 결과가 같다."""

    http_status = 502
    message = "BE 가 콜백을 거부했습니다"


def _headers() -> dict[str, str]:
    api_key = get_settings().internal_api_key

    if api_key is None:
        logger.error("INTERNAL_API_KEY 미설정으로 콜백을 보낼 수 없습니다")
        raise AIServiceError("INTERNAL_API_KEY 가 설정되지 않았습니다")

    return {"X-Internal-Api-Key": api_key.get_secret_value()}


async def _post(path: str, payload: dict) -> None:
    """콜백을 한 번 전송한다. 재시도 판단은 예외 종류로 구분한다."""
    settings = get_settings()
    url = f"{settings.be_base_url.rstrip('/')}{path}"

    try:
        async with httpx.AsyncClient(
            timeout=settings.callback_timeout_seconds
        ) as client:
            response = await client.post(url, json=payload, headers=_headers())
    except httpx.HTTPError as e:
        # 타임아웃·연결 실패는 재전송 대상이다
        logger.warning("콜백 전송에 실패했습니다: %s", path)
        raise InfraError() from e

    if response.status_code == _SUCCESS_STATUS:
        return

    if response.status_code >= 500:
        logger.warning("BE 오류 응답: %s %d", path, response.status_code)
        raise InfraError()

    logger.error("BE 가 콜백을 거부했습니다: %s %d", path, response.status_code)
    raise CallbackRejectedError()


async def _send(path: str, payload: dict) -> None:
    settings = get_settings()

    await call_with_retry(
        lambda: _post(path, payload),
        max_retries=settings.provider_max_retries,
        base_delay=settings.provider_retry_base_delay,
    )


async def send_status(callback: AnalysisStatusCallback) -> None:
    """진행 상태를 전달한다.

    Raises:
        InfraError: 재시도 한도를 넘긴 일시적 오류.
        CallbackRejectedError: BE 가 요청을 거부함.
    """
    await _send(
        f"/internal/analysis-jobs/{callback.job_id}/status",
        callback.model_dump(mode="json", by_alias=True, exclude_none=True),
    )


async def send_result(callback: AnalysisResultCallback) -> None:
    """분석 결과를 전달한다.

    Raises:
        InfraError: 재시도 한도를 넘긴 일시적 오류.
        CallbackRejectedError: BE 가 요청을 거부함.
    """
    await _send(
        f"/internal/analysis-jobs/{callback.job_id}/result",
        callback.model_dump(mode="json", by_alias=True),
    )


async def try_send_status(callback: AnalysisStatusCallback) -> bool:
    """진행 상태 전달을 시도하되 실패해도 예외를 내지 않는다.

    진행률 표시가 잠시 갱신되지 않을 뿐이므로, 이미 수행한 분석 단계를
    버리는 것보다 계속 진행하는 편이 낫다.

    Returns:
        전송 성공 여부.
    """
    try:
        await send_status(callback)
    except AIServiceError as e:
        logger.warning("상태 콜백을 건너뜁니다: %s", type(e).__name__)
        return False
    return True
