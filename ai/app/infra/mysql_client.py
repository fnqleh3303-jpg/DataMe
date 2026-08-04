"""MySQL 조회.

읽기 전용 계정으로 analyze_job 만 조회한다. 암호문과 키는 반환값으로만 전달하고
로그·예외에 남기지 않는다.
"""

import logging
from contextlib import asynccontextmanager
from dataclasses import dataclass

import aiomysql

from app.core.config import get_settings
from app.core.exceptions import InfraError

logger = logging.getLogger(__name__)

_SELECT_JOB = """
    SELECT job_id, user_id, relation_id, crypt_text, iv, wrapped_aes_key
    FROM analysis_job
    WHERE job_id = %s
"""


@dataclass(frozen=True)
class AnalyzeJob:
    """분석 대상 암호문. 평문 복호화는 상위 계층이 담당한다."""

    job_id: int
    user_id: int
    relation_id: int
    crypt_text: bytes
    iv: bytes
    wrapped_aes_key: bytes


@asynccontextmanager
async def _connection():
    """단건 조회용 연결. 워커가 순차 처리하므로 풀을 두지 않는다."""
    settings = get_settings()
    password = settings.mysql_password

    try:
        conn = await aiomysql.connect(
            host=settings.mysql_host,
            port=settings.mysql_port,
            db=settings.mysql_database,
            user=settings.mysql_user,
            password=password.get_secret_value() if password else "",
        )
    except Exception as e:
        logger.error("MySQL 연결에 실패했습니다")
        raise InfraError() from e

    try:
        yield conn
    finally:
        conn.close()


async def fetch_analyze_job(job_id: int) -> AnalyzeJob | None:
    """job_id 로 분석 작업을 조회한다. 없으면 None 을 반환한다."""
    async with _connection() as conn:
        try:
            async with conn.cursor() as cursor:
                await cursor.execute(_SELECT_JOB, (job_id,))
                row = await cursor.fetchone()
        except Exception as e:
            logger.error("analyze_job 조회에 실패했습니다: jobId=%s", job_id)
            raise InfraError() from e

    if row is None:
        return None

    return AnalyzeJob(
        job_id=row[0],
        user_id=row[1],
        relation_id=row[2],
        crypt_text=row[3],
        iv=row[4],
        wrapped_aes_key=row[5],
    )