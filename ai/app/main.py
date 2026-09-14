"""DataMe AI 서버 진입점."""

import asyncio
import logging
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, Request
from fastapi.responses import JSONResponse

from app.api.deps import verify_internal_api_key
from app.api.crawler import router as crawler_router
from app.api.mirror import router as mirror_router
from app.api.persona import router as persona_router
from app.api.public_chat import router as public_chat_router
from app.core.config import get_settings
from app.core.exceptions import AIServiceError, VectorStoreError
from app.core.logging import configure_logging
from app.infra.qdrant_client import ensure_collection
from app.crawler.runner import run_forever as crawler_run_forever
from app.worker.consumer import run_forever

logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    configure_logging()
    settings = get_settings()

    if settings.internal_api_key is None:
        logger.warning(
            "INTERNAL_API_KEY 미설정 - 모든 /internal 요청이 401 로 거부됩니다"
        )

    try:
        await ensure_collection()
    except VectorStoreError:
        logger.warning("Qdrant 준비에 실패했습니다. 벡터 기능이 동작하지 않습니다")

    worker: asyncio.Task[None] | None = None

    if settings.worker_enabled:
        worker = asyncio.create_task(run_forever())
    else:
        logger.info("WORKER_ENABLED 가 false 이므로 분석 워커를 시작하지 않습니다")

    crawler: asyncio.Task[None] | None = None

    if settings.crawler_enabled:
        crawler = asyncio.create_task(crawler_run_forever())
    else:
        logger.info("CRAWLER_ENABLED 가 false 이므로 빵집 크롤러를 시작하지 않습니다")

    try:
        yield
    finally:
        for task in (worker, crawler):
            if task is not None:
                task.cancel()
                try:
                    await task
                except asyncio.CancelledError:
                    pass


app = FastAPI(title="DataMe AI", lifespan=lifespan)


@app.exception_handler(AIServiceError)
async def handle_ai_service_error(
    request: Request, exc: AIServiceError
) -> JSONResponse:
    """도메인 예외를 지정된 상태코드로 변환한다.

    응답 본문에는 exc.message 만 담는다. 원본 SDK 메시지나 요청 본문이
    섞여 나가지 않도록 예외 생성 시점에 이미 차단돼 있다.
    """
    logger.warning("요청 실패: %s", type(exc).__name__)
    return JSONResponse(
        status_code=exc.http_status,
        content={"errorCode": exc.analysis_error_code.value, "message": exc.message},
    )


# /internal 전체에 내부 인증을 적용한다. /health 와 /docs 는 대상이 아니다.
app.include_router(crawler_router, dependencies=[Depends(verify_internal_api_key)])
app.include_router(mirror_router, dependencies=[Depends(verify_internal_api_key)])
app.include_router(persona_router, dependencies=[Depends(verify_internal_api_key)])
app.include_router(public_chat_router, dependencies=[Depends(verify_internal_api_key)])

@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}

