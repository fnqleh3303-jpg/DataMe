"""분석 워커 검증. 실제 Redis·MySQL·BE 없이 동작한다."""

import asyncio
import json
from datetime import UTC, datetime, timedelta
from typing import Any

import pytest
from redis.exceptions import RedisError

from app.analysis.embedding import FakeEmbedder
from app.analysis.kakao_parser import KakaoChatParser
from app.analysis.models import Message
from app.analysis.parser import ChatParser, FakeChatParser
from app.analysis.statistics import ChatStatistics
from app.core.exceptions import (
    AIServiceError,
    ChatParseError,
    DecryptionError,
    InfraError,
)
from app.infra.mysql_client import AnalysisJob
from app.schemas.analysis import (
    AnalysisErrorCode,
    AnalysisProfile,
    AnalysisQueueMessage,
    AnalysisStatus,
    AttachmentType,
)
from app.worker import consumer, pipeline

BASE = datetime(2026, 7, 1, 10, 0, tzinfo=UTC)
OWNER = "민서"

MESSAGE = AnalysisQueueMessage(job_id=1024, user_id=77, relation_id=3, owner_name=OWNER)
RAW_MESSAGE = json.dumps(
    {"jobId": 1024, "userId": 77, "relationId": 3, "ownerName": OWNER}
)
JOB = AnalysisJob(
    job_id=1024,
    user_id=77,
    relation_id=3,
    crypt_text=b"cipher",
    iv=b"iv",
    aes_key=b"key",
)
PROFILE = AnalysisProfile(
    conversation_type="고양이형",
    conversation_type_intro="상대를 먼저 살핍니다",
    preference_energy=48,
    reaction=81,
    reply_speed=55,
    participation_rate=63,
    expression=69,
)
ATTACHMENT = AttachmentType(
    avoidant_attachment=18, anxious_attachment=24, secure_attachment=58
)


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


def _parser() -> FakeChatParser:
    return FakeChatParser(
        tuple(
            Message(OWNER, content, BASE + timedelta(minutes=i))
            for i, content in enumerate(
                ["아니 근데 진짜 대박이다", "오늘 저녁 뭐 먹을까", "ㅇㅇ"]
            )
        )
    )


class _Recorder:
    """콜백 발신을 기록하는 대역."""

    def __init__(self, *, fail_result: bool = False) -> None:
        self.statuses: list[Any] = []
        self.results: list[Any] = []
        self._fail_result = fail_result

    async def try_send_status(self, callback: Any) -> bool:
        self.statuses.append(callback)
        return True

    async def send_status(self, callback: Any) -> None:
        self.statuses.append(callback)

    async def send_result(self, callback: Any) -> None:
        if self._fail_result:
            raise InfraError()
        self.results.append(callback)

    @property
    def status_sequence(self) -> list[AnalysisStatus]:
        return [c.status for c in self.statuses]


@pytest.fixture
def recorder(monkeypatch: pytest.MonkeyPatch) -> _Recorder:
    rec = _Recorder()
    monkeypatch.setattr(pipeline, "try_send_status", rec.try_send_status)
    monkeypatch.setattr(pipeline, "send_status", rec.send_status)
    monkeypatch.setattr(pipeline, "send_result", rec.send_result)
    return rec


@pytest.fixture
def happy_path(monkeypatch: pytest.MonkeyPatch) -> None:
    """조회·복호화·LLM stub 을 성공 경로로 채운다."""

    async def _fetch(job_id: int) -> AnalysisJob:
        return JOB

    def _decrypt(job: AnalysisJob) -> str:
        return "복호화된 원문"

    async def _analyze(
        conversation: Any, statistics: ChatStatistics, **kwargs: Any
    ) -> Any:
        return PROFILE, ATTACHMENT, "질문이 많습니다", "말하게 만드는 편입니다", []

    async def _replace(*args: Any, **kwargs: Any) -> int:
        return 0

    monkeypatch.setattr(pipeline, "fetch_analysis_job", _fetch)
    monkeypatch.setattr(pipeline, "decrypt", _decrypt)
    monkeypatch.setattr(pipeline, "analyze_with_llm", _analyze)
    monkeypatch.setattr(pipeline, "replace_chunks", _replace)


# --- 정상 흐름 ---


@pytest.mark.anyio
async def test_상태_전이_순서(recorder: _Recorder, happy_path: None) -> None:
    await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    assert recorder.status_sequence == [
        AnalysisStatus.VALIDATING,
        AnalysisStatus.PARSING,
        AnalysisStatus.ANALYZING,
    ]


@pytest.mark.anyio
async def test_결과_콜백_구성(recorder: _Recorder, happy_path: None) -> None:
    await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    result = recorder.results[0]

    assert result.job_id == 1024
    assert result.user_id == 77
    assert result.profile.conversation_type == "고양이형"
    assert result.attachment_type.secure_attachment == 58
    assert result.word_analysis.observation == "질문이 많습니다"
    assert result.encrypted_items == []
    assert result.source_deleted is True


@pytest.mark.anyio
async def test_규칙_통계가_결과에_반영된다(
    recorder: _Recorder, happy_path: None
) -> None:
    """wordAnalysis 의 비율값은 LLM 이 아니라 규칙 집계 결과다."""
    await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    word_analysis = recorder.results[0].word_analysis

    assert 0 <= word_analysis.question_rate <= 100
    assert 0 <= word_analysis.lmao_rate <= 100


@pytest.mark.anyio
async def test_벡터_저장을_호출한다(
    monkeypatch: pytest.MonkeyPatch, recorder: _Recorder, happy_path: None
) -> None:
    calls: list[dict[str, Any]] = []

    async def _replace(chunks: Any, **kwargs: Any) -> int:
        calls.append(kwargs)
        return len(chunks)

    monkeypatch.setattr(pipeline, "replace_chunks", _replace)

    await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    assert calls[0]["user_id"] == 77
    assert calls[0]["relation_id"] == 3


# --- 실패 처리 ---


@pytest.mark.anyio
async def test_작업이_없으면_실패(
    monkeypatch: pytest.MonkeyPatch, recorder: _Recorder, happy_path: None
) -> None:
    async def _fetch(job_id: int) -> None:
        return None

    monkeypatch.setattr(pipeline, "fetch_analysis_job", _fetch)

    with pytest.raises(AIServiceError):
        await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    assert recorder.statuses[-1].status is AnalysisStatus.FAILED


@pytest.mark.anyio
@pytest.mark.parametrize(
    ("error", "expected_code"),
    [
        (DecryptionError(), AnalysisErrorCode.DECRYPTION_FAILED),
        (ChatParseError(), AnalysisErrorCode.PARSE_FAILED),
        (InfraError(), AnalysisErrorCode.INTERNAL_ERROR),
    ],
)
async def test_단계_실패가_errorcode_로_매핑된다(
    monkeypatch: pytest.MonkeyPatch,
    recorder: _Recorder,
    happy_path: None,
    error: AIServiceError,
    expected_code: AnalysisErrorCode,
) -> None:
    def _decrypt(job: AnalysisJob) -> str:
        raise error

    monkeypatch.setattr(pipeline, "decrypt", _decrypt)

    with pytest.raises(AIServiceError):
        await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    failed = recorder.statuses[-1]

    assert failed.status is AnalysisStatus.FAILED
    assert failed.error_code is expected_code


@pytest.mark.anyio
async def test_빈_파싱_결과는_실패(recorder: _Recorder, happy_path: None) -> None:
    with pytest.raises(ChatParseError):
        await pipeline.run(MESSAGE, parser=FakeChatParser(()), embedder=FakeEmbedder())

    assert recorder.statuses[-1].error_code is AnalysisErrorCode.PARSE_FAILED


@pytest.mark.anyio
async def test_실패시_진행률이_보존된다(
    monkeypatch: pytest.MonkeyPatch, recorder: _Recorder, happy_path: None
) -> None:
    """PARSING 단계까지 진행한 뒤 실패하면 그 진행률이 담긴다."""

    async def _analyze(
        conversation: Any, statistics: ChatStatistics, **kwargs: Any
    ) -> Any:
        raise InfraError()

    monkeypatch.setattr(pipeline, "analyze_with_llm", _analyze)

    with pytest.raises(AIServiceError):
        await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    assert recorder.statuses[-1].progress == 70


@pytest.mark.anyio
async def test_예기치_못한_오류도_failed_로_알린다(
    monkeypatch: pytest.MonkeyPatch, recorder: _Recorder, happy_path: None
) -> None:
    def _decrypt(job: AnalysisJob) -> str:
        raise RuntimeError("알 수 없는 오류")

    monkeypatch.setattr(pipeline, "decrypt", _decrypt)

    with pytest.raises(AIServiceError):
        await pipeline.run(MESSAGE, parser=_parser(), embedder=FakeEmbedder())

    assert recorder.statuses[-1].error_code is AnalysisErrorCode.INTERNAL_ERROR


# --- 컨슈머 ---


class _StubRedis:
    """Redis 대역. 큐를 리스트로 흉내낸다."""

    def __init__(
        self, *, pending: list[str] | None = None, error: bool = False
    ) -> None:
        self.pending = pending or []
        self.processing: list[str] = []
        self._error = error

    async def blmove(self, first: str, second: str, **kwargs: Any) -> str | None:
        if self._error:
            raise RedisError("연결 실패")
        if not self.pending:
            return None
        raw = self.pending.pop()
        self.processing.append(raw)
        return raw

    async def lrange(self, key: str, start: int, end: int) -> list[str]:
        if self._error:
            raise RedisError("연결 실패")
        return list(self.processing)

    async def lrem(self, key: str, count: int, value: str) -> int:
        if value in self.processing:
            self.processing.remove(value)
            return 1
        return 0


@pytest.fixture
def stub_redis(monkeypatch: pytest.MonkeyPatch) -> _StubRedis:
    redis = _StubRedis()
    monkeypatch.setattr(consumer, "get_redis", lambda: redis)
    return redis


@pytest.mark.anyio
async def test_큐가_비면_대기_후_반환(stub_redis: _StubRedis) -> None:
    assert await consumer.consume_once(parser=_parser()) is False


@pytest.mark.anyio
async def test_처리_후_processing_에서_제거된다(
    monkeypatch: pytest.MonkeyPatch, stub_redis: _StubRedis
) -> None:
    async def _run(message: Any, **kwargs: Any) -> None:
        return None

    monkeypatch.setattr(pipeline, "run", _run)
    stub_redis.pending.append(RAW_MESSAGE)

    assert await consumer.consume_once(parser=_parser()) is True
    assert stub_redis.processing == []


@pytest.mark.anyio
async def test_실패해도_processing_에서_제거된다(
    monkeypatch: pytest.MonkeyPatch, stub_redis: _StubRedis
) -> None:
    """남겨두면 다음 기동 때 FAILED 콜백이 중복으로 나간다."""

    async def _run(message: Any, **kwargs: Any) -> None:
        raise InfraError()

    monkeypatch.setattr(pipeline, "run", _run)
    stub_redis.pending.append(RAW_MESSAGE)

    await consumer.consume_once(parser=_parser())

    assert stub_redis.processing == []


@pytest.mark.anyio
async def test_해석할_수_없는_메시지는_폐기한다(stub_redis: _StubRedis) -> None:
    """jobId 를 모르면 FAILED 를 보낼 대상도 없다."""
    stub_redis.pending.append("깨진 메시지")

    assert await consumer.consume_once(parser=_parser()) is True
    assert stub_redis.processing == []


@pytest.mark.anyio
async def test_잔여_항목을_failed_로_정리한다(
    monkeypatch: pytest.MonkeyPatch, stub_redis: _StubRedis
) -> None:
    sent: list[Any] = []

    async def _send_status(callback: Any) -> None:
        sent.append(callback)

    monkeypatch.setattr(consumer, "send_status", _send_status)
    stub_redis.processing.append(RAW_MESSAGE)

    count = await consumer.recover_orphans()

    assert count == 1
    assert sent[0].status is AnalysisStatus.FAILED
    assert sent[0].error_code is AnalysisErrorCode.INTERNAL_ERROR
    assert stub_redis.processing == []


@pytest.mark.anyio
async def test_잔여_항목이_없으면_아무것도_하지_않는다(
    stub_redis: _StubRedis,
) -> None:
    assert await consumer.recover_orphans() == 0


@pytest.mark.anyio
async def test_큐_조회_실패는_무시한다(monkeypatch: pytest.MonkeyPatch) -> None:
    """기동 시 Redis 가 아직 준비되지 않았을 수 있다."""
    monkeypatch.setattr(consumer, "get_redis", lambda: _StubRedis(error=True))

    assert await consumer.recover_orphans() == 0

# --- 워커 배선 ---


@pytest.mark.anyio
async def test_기본_파서는_실제_카카오_파서(
    monkeypatch: pytest.MonkeyPatch, stub_redis: _StubRedis
) -> None:
    """fake 가 기본값이면 워커를 켜는 순간부터 전건이 파싱 실패로 끝난다."""
    used: list[ChatParser] = []

    async def _consume_once(*, parser: ChatParser) -> bool:
        used.append(parser)
        raise asyncio.CancelledError

    monkeypatch.setattr(consumer, "consume_once", _consume_once)

    with pytest.raises(asyncio.CancelledError):
        await consumer.run_forever()

    assert isinstance(used[0], KakaoChatParser)


@pytest.mark.anyio
async def test_주입한_파서가_우선한다(
    monkeypatch: pytest.MonkeyPatch, stub_redis: _StubRedis
) -> None:
    used: list[ChatParser] = []

    async def _consume_once(*, parser: ChatParser) -> bool:
        used.append(parser)
        raise asyncio.CancelledError

    monkeypatch.setattr(consumer, "consume_once", _consume_once)
    injected = FakeChatParser()

    with pytest.raises(asyncio.CancelledError):
        await consumer.run_forever(parser=injected)

    assert used[0] is injected
