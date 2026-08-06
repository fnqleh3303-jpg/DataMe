"""LLM 프로필 분석 검증. 실제 API 호출 없이 동작한다."""

from datetime import UTC, datetime, timedelta
from typing import Any

import pytest

from app.analysis import profile_analysis
from app.analysis.models import Conversation, Message
from app.analysis.profile_analysis import (
    ProfileAnalysis,
    SegmentObservation,
    analyze,
    format_segment,
    format_statistics,
    split_segments,
    to_contract,
)
from app.analysis.statistics import ChatStatistics, collect
from app.core.config import Settings
from app.core.exceptions import OutputContractError
from app.providers.base import LLMProvider, ModelT

BASE = datetime(2026, 7, 1, 10, 0, tzinfo=UTC)
OWNER = "민서"

OBSERVATION = {
    "topic": "일상 잡담",
    "tone": "짧고 직설적",
    "emotion": "감정 표현이 적음",
    "relationship": "대화를 이끄는 편",
    "facts": ["사용자는 젤리를 좋아한다", "사용자는 대전에 산다"],
}
ANALYSIS = {
    "conversationType": "아니 근데로 시작하는 팩트 폭격기",
    "conversationTypeIntro": "직설적으로 말하지만 상대 말을 놓치지 않아요.",
    "preferenceEnergy": 75,
    "reaction": 60,
    "expression": 70,
    "avoidantAttachment": 20,
    "anxiousAttachment": 30,
    "secureAttachment": 50,
    "observation": "질문으로 대화를 여는 빈도가 높습니다",
    "aiAnalysis": "말하게 만드는 쪽에 가깝습니다",
    "facts": ["사용자는 젤리를 좋아한다", "사용자는 대전에 산다"],
}


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


@pytest.fixture(autouse=True)
def _settings(monkeypatch: pytest.MonkeyPatch) -> None:
    settings = Settings(
        _env_file=None,
        analysis_chunk_size=3,
        analysis_max_chunks=2,
        analysis_temperature=0.3,
    )
    monkeypatch.setattr(profile_analysis, "get_settings", lambda: settings)


class _StubProvider(LLMProvider):
    """호출 순서대로 지정한 응답을 돌려주는 대역."""

    def __init__(self, *, error: Exception | None = None) -> None:
        self._error = error
        self.calls: list[dict[str, Any]] = []

    async def generate_structured(
        self,
        *,
        instructions: str,
        user_content: str,
        output_model: type[ModelT],
        temperature: float | None = None,
    ) -> ModelT:
        self.calls.append(
            {
                "instructions": instructions,
                "user_content": user_content,
                "model": output_model.__name__,
                "temperature": temperature,
            }
        )

        if self._error is not None:
            raise self._error

        payload = OBSERVATION if output_model is SegmentObservation else ANALYSIS
        return output_model.model_validate(payload)

    def stream_text(self, **kwargs: Any) -> Any:
        raise NotImplementedError


def _conversation(count: int, *, others: int = 1) -> Conversation:
    messages = []

    for index in range(count):
        sender = OWNER if index % (others + 1) == 0 else f"상대{index % others}"
        messages.append(
            Message(sender, f"발화 내용 {index}", BASE + timedelta(minutes=index))
        )

    return Conversation(owner_name=OWNER, messages=tuple(messages))


# --- 구간 분할 ---


def test_구간_크기대로_나눈다() -> None:
    """analysis_chunk_size 를 3 으로 고정했다. 상한(2) 아래여야 표본 추출이 안 걸린다."""
    segments = split_segments(_conversation(6))

    assert len(segments) == 2
    assert all(len(segment) == 3 for segment in segments)


def test_상한을_넘으면_표본을_고른다() -> None:
    """analysis_max_chunks 를 2 로 고정했다."""
    segments = split_segments(_conversation(30))

    assert len(segments) == 2


def test_표본은_전체에서_고르게_뽑는다() -> None:
    """최근 대화만 보면 과거의 성향 변화를 놓친다."""
    segments = split_segments(_conversation(30))

    first = segments[0][0].content
    second = segments[1][0].content

    assert first != second
    assert first == "발화 내용 0"


def test_빈_대화는_구간이_없다() -> None:
    assert split_segments(Conversation(OWNER, ())) == []


# --- 포맷 ---


def test_본인과_상대를_구분한다() -> None:
    conversation = _conversation(4)

    formatted = format_segment(list(conversation.messages), conversation)

    assert formatted.startswith("나:")
    assert "상대" in formatted


def test_실명이_들어가지_않는다() -> None:
    conversation = Conversation(
        owner_name=OWNER,
        messages=(
            Message(OWNER, "안녕", BASE),
            Message("양은하", "어 왔어", BASE + timedelta(minutes=1)),
            Message("홍서준", "나도", BASE + timedelta(minutes=2)),
        ),
    )

    formatted = format_segment(list(conversation.messages), conversation)

    assert "양은하" not in formatted
    assert "홍서준" not in formatted
    assert "상대A" in formatted
    assert "상대B" in formatted


def test_pii_가_마스킹된다() -> None:
    conversation = Conversation(
        owner_name=OWNER,
        messages=(Message(OWNER, "내 번호 010-1234-5678 이야", BASE),),
    )

    formatted = format_segment(list(conversation.messages), conversation)

    assert "010-1234-5678" not in formatted
    assert "[전화번호]" in formatted


def test_여러_줄_발화는_한_줄로_합친다() -> None:
    conversation = Conversation(
        owner_name=OWNER, messages=(Message(OWNER, "첫째\n둘째", BASE),)
    )

    formatted = format_segment(list(conversation.messages), conversation)

    assert formatted.count("\n") == 0


def test_통계_요약에_대화_형태가_들어간다() -> None:
    solo = _conversation(4, others=1)
    group = _conversation(9, others=2)

    assert "1:1 대화" in format_statistics(collect(solo), solo)
    assert "단체 대화" in format_statistics(collect(group), group)


# --- 분석 흐름 ---


@pytest.mark.anyio
async def test_구간별_관찰_후_종합한다() -> None:
    provider = _StubProvider()

    await analyze(_conversation(30), collect(_conversation(30)), provider=provider)

    models = [call["model"] for call in provider.calls]

    assert models == ["SegmentObservation", "SegmentObservation", "ProfileAnalysis"]


@pytest.mark.anyio
async def test_종합_단계에_통계와_관찰이_모두_들어간다() -> None:
    provider = _StubProvider()
    conversation = _conversation(9)

    await analyze(conversation, collect(conversation), provider=provider)

    reduce_content = provider.calls[-1]["user_content"]

    assert "[통계 지표]" in reduce_content
    assert "[구간별 관찰]" in reduce_content
    assert "일상 잡담" in reduce_content


@pytest.mark.anyio
async def test_설정된_temperature_를_사용한다() -> None:
    provider = _StubProvider()
    conversation = _conversation(9)

    await analyze(conversation, collect(conversation), provider=provider)

    assert all(call["temperature"] == 0.3 for call in provider.calls)


@pytest.mark.anyio
async def test_계약_위반_응답은_전파된다() -> None:
    provider = _StubProvider(error=OutputContractError())
    conversation = _conversation(9)

    with pytest.raises(OutputContractError):
        await analyze(conversation, collect(conversation), provider=provider)


# --- 계약 변환 ---


def test_규칙_지표는_llm_값을_쓰지_않는다() -> None:
    """replySpeed 와 participationRate 는 계산으로 확정한 값이다."""
    analysis = ProfileAnalysis.model_validate(ANALYSIS)
    statistics = ChatStatistics(
        reply_speed=95,
        participation_rate=63,
        question_rate=31,
        empathy_day_avg=3,
        lmao_rate=22,
        lol_rate=7,
        word_count=(),
    )

    profile, attachment, observation, ai_analysis = to_contract(analysis, statistics)

    assert profile.reply_speed == 95
    assert profile.participation_rate == 63
    assert profile.preference_energy == 75
    assert attachment.secure_attachment == 50
    assert observation == "질문으로 대화를 여는 빈도가 높습니다"
    assert ai_analysis == "말하게 만드는 쪽에 가깝습니다"


def test_계약_제약을_만족한다() -> None:
    analysis = ProfileAnalysis.model_validate(ANALYSIS)

    assert len(analysis.conversation_type) <= 30
    assert len(analysis.conversation_type_intro) <= 100
    assert len(analysis.observation) <= 150
    assert analysis.preference_energy != 50


@pytest.mark.parametrize("field", ["preferenceEnergy", "reaction", "expression"])
def test_중립값은_거부된다(field: str) -> None:
    from pydantic import ValidationError

    with pytest.raises(ValidationError):
        ProfileAnalysis.model_validate({**ANALYSIS, field: 50})


def test_점수_제약_위반은_거부된다() -> None:
    """점수는 절삭할 수 없으므로 모델에서 거부한다."""
    from pydantic import ValidationError

    with pytest.raises(ValidationError):
        ProfileAnalysis.model_validate({**ANALYSIS, "reaction": 101})


@pytest.mark.parametrize(
    ("field", "limit"),
    [
        ("conversationType", 30),
        ("conversationTypeIntro", 100),
        ("observation", 150),
        ("aiAnalysis", 150),
    ],
)
def test_길이_초과는_절삭된다(field: str, limit: int) -> None:
    """모델이 지시한 글자 수를 넘겨도 분석 전체를 실패시키지 않는다."""
    analysis = ProfileAnalysis.model_validate({**ANALYSIS, field: "가" * (limit + 50)})
    statistics = ChatStatistics(
        reply_speed=95,
        participation_rate=63,
        question_rate=31,
        empathy_day_avg=3,
        lmao_rate=22,
        lol_rate=7,
        word_count=(),
    )

    profile, _, observation, ai_analysis = to_contract(analysis, statistics)

    assert len(profile.conversation_type) <= 30
    assert len(profile.conversation_type_intro) <= 100
    assert len(observation) <= 150
    assert len(ai_analysis) <= 150


# --- 지식 문장 ---


@pytest.mark.anyio
async def test_구간_관찰이_종합_단계로_전달된다() -> None:
    provider = _StubProvider()
    conversation = _conversation(9)

    await analyze(conversation, collect(conversation), provider=provider)

    reduce_content = provider.calls[-1]["user_content"]

    assert "사용자는 젤리를 좋아한다" in reduce_content


@pytest.mark.anyio
async def test_종합_결과의_지식_문장을_반환한다() -> None:
    provider = _StubProvider()
    conversation = _conversation(9)

    _, facts = await analyze(conversation, collect(conversation), provider=provider)

    assert [text for text, _ in facts] == [
        "사용자는 젤리를 좋아한다",
        "사용자는 대전에 산다",
    ]
    assert all(isinstance(period, datetime) for _, period in facts)


@pytest.mark.anyio
async def test_구간이_facts_를_초과해도_실패하지_않는다(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    """LLM 이 지시한 개수를 넘겨 반환하는 경우가 있다."""

    class _ManyFactsProvider(_StubProvider):
        async def generate_structured(self, **kwargs: Any) -> Any:
            if kwargs["output_model"] is SegmentObservation:
                payload = {
                    **OBSERVATION,
                    "facts": [f"사용자는 사실{i}이다" for i in range(20)],
                }
                return SegmentObservation.model_validate(payload)
            return await super().generate_structured(**kwargs)

    conversation = _conversation(9)

    result, _ = await analyze(
        conversation, collect(conversation), provider=_ManyFactsProvider()
    )

    assert result.conversation_type == ANALYSIS["conversationType"]


def test_지식_문장에_pii_가_남지_않는다() -> None:
    from app.analysis.profile_analysis import clean_facts

    analysis = ProfileAnalysis.model_validate(
        {**ANALYSIS, "facts": ["사용자의 번호는 010-1234-5678 이다"]}
    )

    facts = clean_facts(analysis, {}, BASE)

    assert "010-1234-5678" not in facts[0][0]
    assert "[전화번호]" in facts[0][0]


def test_지식_문장_길이_제한() -> None:
    from app.analysis.profile_analysis import _FACT_MAX_LENGTH, clean_facts

    analysis = ProfileAnalysis.model_validate(
        {
            **ANALYSIS,
            "facts": ["가" * (_FACT_MAX_LENGTH + 1), "사용자는 젤리를 좋아한다"],
        }
    )

    assert [text for text, _ in clean_facts(analysis, {}, BASE)] == [
        "사용자는 젤리를 좋아한다"
    ]


def test_빈_문장은_제외된다() -> None:
    from app.analysis.profile_analysis import clean_facts

    analysis = ProfileAnalysis.model_validate(
        {**ANALYSIS, "facts": ["  ", "사용자는 젤리를 좋아한다", ""]}
    )

    assert [text for text, _ in clean_facts(analysis, {}, BASE)] == [
        "사용자는 젤리를 좋아한다"
    ]


# --- 지식 청크 ---


def test_지식_청크_구성() -> None:
    from app.analysis.vector_store import TYPE_KNOWLEDGE, build_knowledge_chunks

    chunks = build_knowledge_chunks(
        [
            ("사용자는 대전에 산다", BASE),
            ("  ", BASE),
            ("사용자는 젤리를 좋아한다", BASE + timedelta(days=400)),
        ]
    )

    assert len(chunks) == 2
    assert all(chunk.chunk_type == TYPE_KNOWLEDGE for chunk in chunks)
    assert all(not chunk.is_representative for chunk in chunks)
    assert chunks[0].created_at != chunks[1].created_at


def test_지식_청크는_짧아도_검색_대상이다() -> None:
    from app.analysis.vector_store import build_knowledge_chunks

    chunks = build_knowledge_chunks([("짧다", BASE)])

    assert len(chunks) == 1
    assert not chunks[0].is_representative


def test_시점이_최신_우선으로_남는다() -> None:
    from app.analysis.profile_analysis import _collect_fact_periods

    old = SegmentObservation.model_validate(
        {**OBSERVATION, "facts": ["사용자는 대전에 산다"]}
    )
    new = SegmentObservation.model_validate(
        {**OBSERVATION, "facts": ["사용자는 대전에 산다"]}
    )
    later = BASE + timedelta(days=400)

    periods = _collect_fact_periods([old, new], [BASE, later])

    assert list(periods.values()) == [later]


def test_표현이_달라도_시점을_되찾는다() -> None:
    """Reduce 단계가 문장을 다듬어도 원본 시점을 잃지 않는다."""
    from app.analysis.profile_analysis import _resolve_period

    periods = {"사용자는카페에서공부하는것을선호한다": BASE}
    later = BASE + timedelta(days=400)

    found = _resolve_period("사용자는 카페에서 공부하는 것을 선호한다.", periods, later)

    assert found == BASE
