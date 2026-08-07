"""LLM 기반 프로필 분석.

규칙으로 확정할 수 없는 지표만 다룬다. 응답 속도나 표현 빈도처럼 계산
가능한 값은 statistics 에서 이미 산출했으며, 여기서는 그 결과를 근거로
받아 성향과 애착 유형을 판단한다.

대화가 길면 한 번에 넣을 수 없으므로 구간별로 관찰한 뒤 종합한다.
"""

import logging
from datetime import datetime
from typing import Final

from pydantic import Field

from app.analysis.masking import mask
from app.analysis.models import Conversation, Message
from app.analysis.statistics import ChatStatistics
from app.core.config import get_settings
from app.core.exceptions import ChatParseError
from app.providers.base import LLMProvider
from app.schemas.analysis import AnalysisProfile, AttachmentType
from app.schemas.base import NonNeutralScore, Score, StrictModel

logger = logging.getLogger(__name__)

# 구간 관찰문 길이 제한. 종합 단계 프롬프트가 지나치게 길어지지 않게 한다
_OBSERVATION_MAX: Final = 200

# 구간당 지식 문장 상한. 너무 많으면 사소한 사실까지 벡터에 쌓인다
_FACT_MAX_COUNT: Final = 8
_FACT_MAX_LENGTH: Final = 80
# 종합 후 최종 지식 문장 상한
_FACT_TOTAL_MAX: Final = 30
# 지식 문장의 시점 표기 형식. 일 단위까지 쓰면 프롬프트가 길어지고
# "언제쯤" 이상의 정밀도가 필요하지 않다
_FACT_PERIOD_FORMAT: Final = "%Y-%m"


class SegmentObservation(StrictModel):
    """구간 하나에서 관찰한 내용.

    점수를 매기지 않고 서술만 남긴다. 부분만 보고 매긴 점수를 평균 내면
    구간마다 다른 기준이 섞여 종합 결과가 흐려지기 때문이다.

    문자열 길이는 제약하지 않는다. 길이 제한의 목적은 종합 프롬프트가
    길어지지 않게 하는 것이라, 파싱 단계에서 실패시키는 대신
    _format_observations 에서 절삭한다.
    """

    topic: str
    tone: str
    emotion: str
    relationship: str
    facts: list[str] = Field(default_factory=list)


class ProfileAnalysis(StrictModel):
    """종합 판단 결과.

    문자열 길이는 제약하지 않는다. 모델이 지시한 글자 수를 넘기는 경우가
    있는데, 계약 위반으로 분석 전체를 실패시키는 것보다 to_contract 에서
    절삭하는 편이 낫다. 계약 검증은 AnalysisProfile 이 담당한다.
    """

    conversation_type: str
    conversation_type_intro: str
    preference_energy: NonNeutralScore
    reaction: NonNeutralScore
    expression: NonNeutralScore
    avoidant_attachment: Score
    anxious_attachment: Score
    secure_attachment: Score
    observation: str
    ai_analysis: str
    facts: list[str] = Field(default_factory=list)


def split_segments(conversation: Conversation) -> list[list[Message]]:
    """대화를 구간으로 나눈다.

    구간이 상한을 넘으면 전체에서 균등 간격으로 골라낸다. 최근 대화만
    보면 과거의 성향 변화를 놓치기 때문이다.
    """
    settings = get_settings()
    size = settings.analysis_chunk_size
    limit = settings.analysis_max_chunks

    messages = conversation.messages
    segments = [list(messages[i : i + size]) for i in range(0, len(messages), size)]

    if len(segments) <= limit:
        return segments

    step = len(segments) / limit
    sampled = [segments[int(i * step)] for i in range(limit)]

    logger.info("구간 %d개 중 %d개를 표본으로 사용합니다", len(segments), limit)

    return sampled


def format_segment(segment: list[Message], conversation: Conversation) -> str:
    """구간을 프롬프트에 넣을 형태로 만든다.

    PII 를 제거하고 본인 발화를 표시한다. 단체 대화에서는 상대를 A, B 로
    구분해 누구에게 어떻게 반응하는지 읽을 수 있게 하되, 실명은 넣지 않는다.
    """
    aliases = {
        name: f"상대{chr(ord('A') + index)}"
        for index, name in enumerate(sorted(conversation.other_names))
    }

    lines = []

    for message in segment:
        if message.sender == conversation.owner_name:
            speaker = "나"
        else:
            speaker = aliases.get(message.sender, "상대")

        content = mask(message.content).replace("\n", " ")
        lines.append(f"{speaker}: {content}")

    return "\n".join(lines)


def format_statistics(statistics: ChatStatistics, conversation: Conversation) -> str:
    """규칙으로 산출한 지표를 판단 근거로 제시한다."""
    words = ", ".join(f"{word}({count}회)" for word, count in statistics.word_count[:5])
    scope = (
        f"{conversation.participant_count}명이 참여한 단체 대화"
        if conversation.is_group
        else "1:1 대화"
    )

    return "\n".join(
        [
            f"- 대화 형태: {scope}",
            f"- 응답 속도 점수: {statistics.reply_speed} (100에 가까울수록 빠름)",
            f"- 대화 참여율 점수: {statistics.participation_rate} (참여자 수 대비 환산)",
            f"- 질문 형식 발화 비율: {statistics.question_rate}%",
            f"- 공감 표현 발화 비율: {statistics.empathy_day_avg}%",
            f"- ㅋ 표현 발화 비율: {statistics.lmao_rate}%",
            f"- ㅎ 표현 발화 비율: {statistics.lol_rate}%",
            f"- 자주 쓰는 표현: {words or '없음'}",
        ]
    )


_MAP_INSTRUCTIONS: Final = """\
너는 대화 분석가다. 아래 대화 구간을 읽고 화자 "나"의 특징을 관찰해 JSON으로 답한다.

관찰 항목:
- topic: 주로 어떤 이야기를 나누는지. 일상 잡담, 업무·용건 전달, 약속 조율,
  고민 상담, 정보 공유 등 대화의 실질적 성격을 구체적으로 쓴다
- tone: 말투와 어휘 선택의 특징
- emotion: 감정 표현 방식과 정도
- relationship: 상대에게 반응하는 방식과 대화에서의 위치
- facts: 대화에서 드러난 화자 "나"에 관한 사실. 최대 8개

규칙:
- 각 항목은 200자 이내 한국어로 쓴다 
- 점수를 매기지 말고 관찰한 사실만 서술한다 
- 근거가 부족하면 단정하지 말고 "판단하기 어렵다"고 쓴다
- 반드시 JSON 형식으로만 답한다
- facts 는 다음 기준으로 뽑는다
  - 취향·선호(음식, 취미, 좋아하고 싫어하는 것), 상황·관계(직업, 사는 곳, 가족),
    경험·계획을 담는다
  - "사용자는 ~다" 형태의 3인칭 서술로 쓰고 80자 이내로 한다
  - 성격이나 태도는 쓰지 않는다. 그건 별도 항목에서 분석한다
    쓰지 말 것: "유머 감각이 뛰어나다", "소통을 중요시한다", "배려심이 있다"
    쓸 것: "젤리와 초콜릿을 좋아한다", "대전에 산다", "러닝을 한다"
  - 구체적인 대상(음식·장소·활동·소속·사람)이 문장에 반드시 들어가야 한다
  - 대상 없이 성향만 서술하는 문장은 넣지 않는다
  - 상대에 관한 정보는 넣지 않는다. 화자 "나" 의 사실만 쓴다
  - 오늘 점심 메뉴처럼 일회성이고 곧 무의미해질 내용은 제외한다
  - 대화에서 확인되지 않은 내용을 추측해 쓰지 않는다
  - 근거가 없으면 빈 배열로 둔다

출력 형식:
{"topic": "...", "tone": "...", "emotion": "...", "relationship": "...", "facts": ["사용자는 ...", "..."]}
"""

# BE 는 각 점수를 양극 축으로 해석한다. 50 초과가 앞쪽 유형, 미만이 뒤쪽이며
# 반대 극의 값은 100 에서 뺀 값이다. 프롬프트의 "높을수록" 서술은 반드시
# 앞쪽 유형과 같은 방향이어야 한다.
#
#   preferenceEnergy   공주형(에겐) / 장군형(테토)   ← LLM 산출
#   reaction           천사형       / 악마형          ← LLM 산출
#   expression         풍부형       / 과묵형          ← LLM 산출
#   replySpeed         토끼형       / 거북이형        ← 규칙 산출(statistics)
#   participationRate  진행자형     / 청중형          ← 규칙 산출(statistics)
#
# 관계 안정성은 AI 가 내지 않는다. BE 가 애착 3축에서 파생한다.
#   관계 안정성 = (secure + (100 - anxious) + (100 - avoidant)) / 3

_REDUCE_INSTRUCTIONS: Final = """\
너는 대화 분석가다. 여러 구간의 관찰 결과와 통계 지표를 종합해 화자의 프로필을 JSON으로 만든다.

점수 항목 (0~100 정수, 50은 사용 금지):
각 항목은 양극을 잇는 축이다. 점수는 높은 쪽 극에 얼마나 가까운지를 뜻하고,
반대 극의 값은 100에서 뺀 값이다. 어느 쪽도 더 낫지 않다.
5나 10의 배수로 어림하지 말고 1점 단위로 정확히 준다.
근거의 강도 차이를 점수 차이로 드러낸다. 예: 62, 71, 47, 83

- preferenceEnergy: 관계를 끌고 가는 방식
  높을수록 - 부드럽고 섬세하다. 상대에 맞춰 흐름을 따라가고, 밀어붙이기보다
             분위기와 감정을 먼저 살핀다
  낮을수록 - 직진하고 주도한다. 먼저 제안하고 결정하며 대화를 끌고 간다
  주의: 공감 표현의 양이 아니라 관계를 운전하는 쪽이 누구인지를 본다.
        리액션이 많아도 약속을 먼저 잡고 화제를 바꾸는 쪽이면 낮게 준다

- reaction: 상대 발화에 반응하는 정도
  높을수록 - 맞장구, 되묻기, 감탄으로 상대 말을 받아준다
  낮을수록 - 필요한 말만 하고 넘어간다
  주의: 자기 이야기를 많이 하는 것과 구분한다. 그건 expression 이다

- expression: 자기 감정과 생각을 드러내는 정도
  높을수록 - 자기 상태와 속내를 길고 구체적으로 말한다
  낮을수록 - 짧게 끊고 속내를 잘 꺼내지 않는다
  주의: 상대에게 반응하는 양과 구분한다. 그건 reaction 이다

세 축은 서로 다른 것을 본다. 한 사람이 셋 다 높거나 셋 다 낮을 수는 있지만,
근거 없이 같은 방향으로 몰지 말고 각각 따로 판단한다.

애착 유형 (각각 0~100 정수, 서로 독립적으로 평가한다):
- avoidantAttachment: 거리를 두고 감정 표현을 아끼는 성향
- anxiousAttachment: 관계를 확인받고 싶어 하고 반응에 민감한 성향
- secureAttachment: 안정적으로 관계를 유지하고 솔직하게 표현하는 성향
세 값의 합을 맞추려 하지 말고 각 성향이 얼마나 드러나는지를 따로 판단한다.
이 세 값으로 관계 안정성이 파생되므로, 확신이 없다고 모두 중간값으로 두면
관계 안정성이 의미를 잃는다.
세 값도 1점 단위로 준다. 5나 10의 배수로 어림하면 두 값이 같아져
대표 유형을 정할 수 없다. 가장 높은 값은 반드시 하나여야 한다.

서술 항목:
- conversationType: 대화 유형을 별명처럼 표현한 한 줄. 30자 이내.
  동물이나 사물에 빗대거나, 겉모습과 속마음의 반전을 담으면 좋다.
  좋은 예: "선톡은 어렵지만 답장은 진심인 고양이형"
           "공감 폭주 골든 리트리버형"
           "아니 근데로 시작하는 팩트 폭격기"
           "말수는 적지만 결정적일 때 나서는 해결사형"
  나쁜 예: "친한 친구 같은 유머러스한 대화" (설명문이라 별명이 아니다)
           "적극적인 소통 스타일" (특징이 없다)
           "유머로 분위기를 띄우는 친구형" (누구에게나 붙일 수 있다)
  작성 규칙:
  - 대화의 주된 성격(잡담·업무·약속 조율·상담 등)이 별명에 드러나야 한다
  - 통계의 "자주 쓰는 표현"에 나온 말버릇을 가능하면 하나 녹여낸다
  - "유머러스한", "친근한", "적극적인" 같은 흔한 수식어에 기대지 말고
    이 사람에게만 해당하는 특징을 찾는다
  - 구간별 관찰에서 반복적으로 나타난 행동을 근거로 삼는다
  - 근거 없이 동물이나 사물에 빗대지 않는다. 비유를 쓸 거면
    대화에서 드러난 특징과 연결되어야 한다
- conversationTypeIntro: 대화 방식 설명. 100자 이내, "~해요" 체    
- observation: 통계에서 드러난 특징. 한 문장, 150자 이내 (공백 포함)
- aiAnalysis: 그 특징이 의미하는 바. 한 문장, 150자 이내 (공백 포함)
  예: "말하게 만드는 쪽에 가깝습니다" (15자)
  길이를 반드시 지킨다. 넘칠 것 같으면 문장을 줄인다.
- facts: 구간별로 수집된 지식 문장을 중복 없이 정리한 목록
  - 구간에서 수집된 문장을 최대한 보존한다. 판단이 애매하면 남긴다
  - 같은 사실을 다르게 표현한 문장들만 하나로 합친다
    (예: "카페에서 공부하는 것을 선호한다" 와 "카페에서 공부할 계획이다" → 하나로)
  - "사용자는 ~다" 형태의 3인칭 서술을 유지한다
  - 성격만 서술하고 구체적 대상이 없는 문장은 제외한다
    제외 예: "유머 감각이 뛰어나다", "소통을 중요시한다"
    유지 예: "젤리와 초콜릿을 좋아한다", "대전에 산다", "카카오페이로 송금한다"
  - 원문 표현을 유지하고 새로 요약하거나 지어내지 않는다
  - 10개 이상 남기는 것을 목표로 한다

규칙:
- 통계 지표를 근거로 삼되 관찰 내용의 맥락을 함께 반영한다
- 점수는 반드시 50을 피한다. 어느 쪽으로든 기울어야 한다
- 모든 점수는 1점 단위로 준다. 5나 10의 배수로 어림하지 않는다
- 애착 3축의 최고값은 하나여야 한다. 동률이면 근거를 다시 보고 1점이라도 차이를 둔다
- 길이 제한을 넘기지 않는다
- 반드시 JSON 형식으로만 답한다

출력 형식:
{"conversationType": "...", "conversationTypeIntro": "...", "preferenceEnergy": 0, "reaction": 0, "expression": 0, "avoidantAttachment": 0, "anxiousAttachment": 0, "secureAttachment": 0, "observation": "...", "aiAnalysis": "...", "facts": ["...", "..."]}
"""


def _format_observations(observations: list[SegmentObservation]) -> str:
    blocks = []

    for index, item in enumerate(observations, start=1):
        facts = "\n".join(f"  - {fact}" for fact in item.facts) or "  - 없음"
        blocks.append(
            f"[구간 {index}]\n"
            f"주제: {_truncate(item.topic, _OBSERVATION_MAX)}\n"
            f"말투: {_truncate(item.tone, _OBSERVATION_MAX)}\n"
            f"감정: {_truncate(item.emotion, _OBSERVATION_MAX)}\n"
            f"관계: {_truncate(item.relationship, _OBSERVATION_MAX)}\n"
            f"사실:\n{facts}"
        )

    return "\n\n".join(blocks)


async def analyze(
    conversation: Conversation,
    statistics: ChatStatistics,
    *,
    provider: LLMProvider,
) -> tuple[ProfileAnalysis, list[tuple[str, datetime]]]:
    """구간별로 관찰한 뒤 통계와 함께 종합한다.

    Returns:
        (종합 분석 결과, (지식 문장, 언급 시점) 목록)
    """
    segments = split_segments(conversation)

    if not segments:
        logger.warning("분석할 구간이 없습니다")
        raise ChatParseError()

    observations = []
    temperature = get_settings().analysis_temperature

    for segment in segments:
        observation = await provider.generate_structured(
            instructions=_MAP_INSTRUCTIONS,
            user_content=format_segment(segment, conversation),
            output_model=SegmentObservation,
            temperature=temperature,
        )
        observation.facts = observation.facts[:_FACT_MAX_COUNT]
        observations.append(observation)

    starts = [segment[0].sent_at for segment in segments]
    periods = _collect_fact_periods(observations, starts)
    fallback = conversation.messages[-1].sent_at

    user_content = "\n\n".join(
        [
            "[통계 지표]",
            format_statistics(statistics, conversation),
            "",
            "[구간별 관찰]",
            _format_observations(observations),
        ]
    )

    analysis = await provider.generate_structured(
        instructions=_REDUCE_INSTRUCTIONS,
        user_content=user_content,
        output_model=ProfileAnalysis,
        temperature=temperature,
    )

    return analysis, clean_facts(analysis, periods, fallback)


def _fact_key(text: str) -> str:
    """문장 매칭용 키. 공백과 문장부호 차이를 무시한다."""
    return "".join(text.split()).rstrip(".!?")


def _collect_fact_periods(
    observations: list[SegmentObservation], starts: list[datetime]
) -> dict[str, datetime]:
    """구간별 지식 문장에 그 구간의 시작 시각을 붙인다.

    같은 사실이 여러 구간에서 언급되면 최신 시각을 남긴다. 지금도 유효한
    정보라는 뜻이기 때문이다.
    """
    periods: dict[str, datetime] = {}

    for observation, started_at in zip(observations, starts, strict=True):
        for fact in observation.facts:
            key = _fact_key(fact)

            if not key:
                continue

            if key not in periods or started_at > periods[key]:
                periods[key] = started_at

    return periods


def _resolve_period(
    text: str, periods: dict[str, datetime], fallback: datetime
) -> datetime:
    """통합된 문장의 시점을 원본에서 되찾는다.

    Reduce 단계가 표현을 다듬어 원문과 어긋날 수 있으므로 완전 일치 →
    부분 포함 순으로 찾고, 실패하면 가장 최근 시각을 쓴다. 시점이 없는
    문장을 만들지 않기 위해서다.
    """
    key = _fact_key(text)

    if key in periods:
        return periods[key]

    for origin_key, period in periods.items():
        if origin_key in key or key in origin_key:
            return period

    return fallback


def clean_facts(
    analysis: ProfileAnalysis, periods: dict[str, datetime], fallback: datetime
) -> list[tuple[str, datetime]]:
    """종합된 지식 문장을 마스킹하고 시점을 붙인다."""
    cleaned: list[tuple[str, datetime]] = []

    for fact in analysis.facts[:_FACT_TOTAL_MAX]:
        text = fact.strip()

        if text and len(text) <= _FACT_MAX_LENGTH:
            cleaned.append((mask(text), _resolve_period(text, periods, fallback)))

    return cleaned


def format_period(moment: datetime) -> str:
    """프롬프트에 표시할 시점 문자열."""
    return moment.strftime(_FACT_PERIOD_FORMAT)


def _truncate(text: str, limit: int) -> str:
    """길이 제약을 초과하면 잘라낸다."""
    stripped = text.strip()
    return stripped if len(stripped) <= limit else stripped[: limit - 1] + "…"


def to_contract(
    analysis: ProfileAnalysis, statistics: ChatStatistics
) -> tuple[AnalysisProfile, AttachmentType, str, str]:
    """LLM 산출물을 계약 모델로 옮긴다.

    replySpeed 와 participationRate 는 규칙으로 확정한 값을 쓴다. LLM 은
    시각 연산과 비율 계산을 신뢰성 있게 수행하지 못하기 때문이다.
    """
    profile = AnalysisProfile(
        conversation_type=_truncate(analysis.conversation_type, 30),
        conversation_type_intro=_truncate(analysis.conversation_type_intro, 100),
        preference_energy=analysis.preference_energy,
        reaction=analysis.reaction,
        reply_speed=statistics.reply_speed,
        participation_rate=statistics.participation_rate,
        expression=analysis.expression,
    )
    attachment = AttachmentType(
        avoidant_attachment=analysis.avoidant_attachment,
        anxious_attachment=analysis.anxious_attachment,
        secure_attachment=analysis.secure_attachment,
    )

    return (
        profile,
        attachment,
        _truncate(analysis.observation, 150),
        _truncate(analysis.ai_analysis, 150),
    )
