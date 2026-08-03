"""분석 파이프라인.

큐 메시지 하나를 받아 조회부터 결과 콜백까지 수행한다. 단계마다 상태를
BE 에 알리고, 실패하면 해당 단계에 대응하는 errorCode 로 FAILED 를 보낸다.

복호화·파싱과 LLM 분석은 아직 stub 이다. 각각 BE 암호화 방식 확정과
S15P11B204-151 에서 교체된다.
"""

import logging

from app.analysis import profile_analysis
from app.analysis.crypto import decrypt_chat, unwrap_aes_key
from app.analysis.embedding import Embedder, OpenAIEmbedder
from app.analysis.models import Conversation
from app.analysis.parser import ChatParser
from app.analysis.statistics import ChatStatistics, collect
from app.analysis.vector_store import (
    build_knowledge_chunks,
    build_style_chunks,
    replace_chunks,
)
from app.core.exceptions import AIServiceError, ChatParseError
from app.infra.callback_client import send_result, send_status, try_send_status
from app.infra.mysql_client import AnalyzeJob, fetch_analyze_job
from app.providers.base import LLMProvider
from app.providers.gemini_provider import GeminiProvider
from app.schemas.analysis import (
    AnalysisProfile,
    AnalysisQueueMessage,
    AnalysisResultCallback,
    AnalysisStatus,
    AnalysisStatusCallback,
    AttachmentType,
    WordAnalysis,
    WordCountItem,
)

logger = logging.getLogger(__name__)

# 각 단계 완료 시점의 진행률
_PROGRESS_VALIDATING = 10
_PROGRESS_PARSING = 30
_PROGRESS_ANALYZING = 70


class JobNotFoundError(AIServiceError):
    """큐에는 있으나 DB 에 해당 작업이 없다. BE 롤백 등으로 발생할 수 있다."""

    http_status = 404
    message = "분석 작업을 찾을 수 없습니다"


async def _notify(job_id: int, status: AnalysisStatus, progress: int) -> None:
    """진행 상태를 알린다. 실패해도 분석을 중단하지 않는다."""
    await try_send_status(
        AnalysisStatusCallback(job_id=job_id, status=status, progress=progress)
    )


async def _notify_failure(job_id: int, error: AIServiceError, progress: int) -> None:
    """실패를 알린다. 이것마저 실패하면 사용자는 재시도할 수 없다."""
    try:
        await send_status(error.to_status_callback(job_id=job_id, progress=progress))
    except AIServiceError:
        logger.error("FAILED 상태 콜백에 실패했습니다: jobId=%s", job_id)


def decrypt(job: AnalyzeJob) -> str:
    """암호문을 평문으로 되돌린다.

    평문은 반환값으로만 오가며 파일이나 로그에 남기지 않는다.
    """
    aes_key = unwrap_aes_key(job.wrapped_aes_key)
    return decrypt_chat(
        job.crypt_text, aes_key=aes_key, iv=job.iv, job_id=job.job_id
    )

async def analyze_with_llm(
    conversation: Conversation,
    statistics: ChatStatistics,
    *,
    provider: LLMProvider,
) -> tuple[AnalysisProfile, AttachmentType, str, str, list[str]]:
    """LLM 으로 의미 해석이 필요한 지표와 지식 문장을 산출한다.

    Returns:
        (프로필, 애착 유형, 관찰, AI 분석, 지식 문장 목록)
    """
    analysis, facts = await profile_analysis.analyze(
        conversation, statistics, provider=provider
    )
    profile, attachment, observation, ai_analysis = profile_analysis.to_contract(
        analysis, statistics
    )
    return profile, attachment, observation, ai_analysis, facts

def _build_result(
    job: AnalyzeJob,
    statistics: ChatStatistics,
    profile: AnalysisProfile,
    attachment: AttachmentType,
    observation: str,
    ai_analysis: str,
) -> AnalysisResultCallback:
    """규칙 지표와 LLM 산출물을 계약 형태로 합친다."""
    return AnalysisResultCallback(
        job_id=job.job_id,
        user_id=job.user_id,
        relation_id=job.relation_id,
        profile=profile,
        attachment_type=attachment,
        word_analysis=WordAnalysis(
            question_rate=statistics.question_rate,
            empathy_day_avg=statistics.empathy_day_avg,
            lmao_rate=statistics.lmao_rate,
            lol_rate=statistics.lol_rate,
            observation=observation,
            ai_analysis=ai_analysis,
        ),
        word_count=[
            WordCountItem(word=word, count=count)
            for word, count in statistics.word_count
        ],
        encrypted_items=[],
        source_deleted=True,
    )


async def run(
    message: AnalysisQueueMessage,
    *,
    parser: ChatParser,
    embedder: Embedder | None = None,
    provider: LLMProvider | None = None,
) -> None:
    """분석 작업 하나를 처리한다.

    Raises:
        AIServiceError: 어느 단계든 실패한 경우. 호출자는 큐 정리만 하면 되며
            FAILED 상태 콜백은 이 함수가 이미 보낸 뒤다.
    """
    job_id = message.job_id
    progress = 0

    try:
        await _notify(job_id, AnalysisStatus.VALIDATING, _PROGRESS_VALIDATING)
        progress = _PROGRESS_VALIDATING

        job = await fetch_analyze_job(job_id)
        if job is None:
            logger.warning("분석 작업이 DB 에 없습니다: jobId=%s", job_id)
            raise JobNotFoundError()

        raw_text = decrypt(job)

        await _notify(job_id, AnalysisStatus.PARSING, _PROGRESS_PARSING)
        progress = _PROGRESS_PARSING

        conversation = parser.parse(raw_text, owner_name=message.owner_name)
        if not conversation.messages:
            logger.warning("파싱 결과가 비어 있습니다: jobId=%s", job_id)
            raise ChatParseError()

        statistics = collect(conversation)

        await _notify(job_id, AnalysisStatus.ANALYZING, _PROGRESS_ANALYZING)
        progress = _PROGRESS_ANALYZING

        profile, attachment, observation, ai_analysis, facts = await analyze_with_llm(
            conversation, statistics, provider=provider or GeminiProvider()
        )

        chunks = build_style_chunks(conversation) + build_knowledge_chunks(
            facts, created_at=conversation.messages[-1].sent_at
        )

        await replace_chunks(
            chunks,
            user_id=job.user_id,
            relation_id=job.relation_id,
            embedder=embedder or OpenAIEmbedder(),
        )


        await send_result(
            _build_result(
                job, statistics, profile, attachment, observation, ai_analysis
            )
        )

        logger.info("분석을 완료했습니다: jobId=%s", job_id)

    except AIServiceError as e:
        logger.warning("분석에 실패했습니다: jobId=%s, %s", job_id, type(e).__name__)
        await _notify_failure(job_id, e, progress)
        raise
    except Exception as e:
        logger.exception("분석 중 예기치 못한 오류: jobId=%s", job_id)
        await _notify_failure(job_id, AIServiceError(), progress)
        raise AIServiceError() from e