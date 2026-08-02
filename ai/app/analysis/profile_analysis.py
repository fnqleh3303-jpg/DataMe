"""LLM 기반 프로필 분석.

규칙으로 확정할 수 없는 지표만 다룬다. 응답 속도나 표현 빈도처럼 계산
가능한 값은 statistics 에서 이미 산출했으며, 여기서는 그 결과를 근거로
받아 성향과 애착 유형을 판단한다.

대화가 길면 한 번에 넣을 수 없으므로 구간별로 관찰한 뒤 종합한다.
"""

import logging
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


class SegmentObservation(StrictModel):
    """구간 하나에서 관찰한 내용.

    점수를 매기지 않고 서술만 남긴다. 부분만 보고 매긴 점수를 평균 내면
    구간마다 다른 기준이 섞여 종합 결과가 흐려지기 때문이다.
    """

    topic: str = Field(max_length=_OBSERVATION_MAX)
    tone: str = Field(max_length=_OBSERVATION_MAX)
    emotion: str = Field(max_length=_OBSERVATION_MAX)
    relationship: str = Field(max_length=_OBSERVATION_MAX)

class ProfileAnalysis(StrictModel):
    """종합 판단 결과. 계약의 profile·attachmentType·서술 필드에 대응한다."""

    
    conversation_type: str = Field(max_length=30)
    conversation_style_summary: str = Field(max_length=100)
    preference_energy: NonNeutralScore
    reaction: NonNeutralScore
    expression: NonNeutralScore
    avoidant_attachment: Score
    anxious_attachment: Score
    secure_attachment: Score
    observation: str = Field(max_length=50)
    ai_analysis: str = Field(max_length=50)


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


def format_statistics(
    statistics: ChatStatistics, conversation: Conversation
) -> str:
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

규칙:
- 점수를 매기지 말고 관찰한 사실만 서술한다
- 각 항목은 200자 이내 한국어로 쓴다
- 근거가 부족하면 단정하지 말고 "판단하기 어렵다"고 쓴다
- 반드시 JSON 형식으로만 답한다

출력 형식:
{"topic": "...", "tone": "...", "emotion": "...", "relationship": "..."}\
"""

_REDUCE_INSTRUCTIONS: Final = """\
너는 대화 분석가다. 여러 구간의 관찰 결과와 통계 지표를 종합해 화자의 프로필을 JSON으로 만든다.

점수 항목 (0~100 정수, 50은 사용 금지):
- preferenceEnergy: 관계에서 주도적으로 에너지를 쓰는 정도. 높을수록 먼저 다가가고 대화를 이끈다
- reaction: 상대 말에 반응하고 공감을 표현하는 정도
- expression: 자신의 감정과 생각을 드러내는 정도

애착 유형 (각각 0~100 정수, 서로 독립적으로 평가한다):
- avoidantAttachment: 거리를 두고 감정 표현을 아끼는 성향
- anxiousAttachment: 관계를 확인받고 싶어 하고 반응에 민감한 성향
- secureAttachment: 안정적으로 관계를 유지하고 솔직하게 표현하는 성향
세 값의 합을 맞추려 하지 말고 각 성향이 얼마나 드러나는지를 따로 판단한다.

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
- conversationStyleSummary: 대화 방식 설명. 100자 이내, "~해요" 체
- observation: 통계에서 드러난 특징 한 줄. 50자 이내
- aiAnalysis: 그 특징이 의미하는 바 한 줄. 50자 이내

규칙:
- 통계 지표를 근거로 삼되 관찰 내용의 맥락을 함께 반영한다
- 점수는 반드시 50을 피한다. 어느 쪽으로든 기울어야 한다
- 길이 제한을 넘기지 않는다
- 반드시 JSON 형식으로만 답한다

출력 형식:
{"conversationType": "...", "conversationStyleSummary": "...", "preferenceEnergy": 0, "reaction": 0, "expression": 0, "avoidantAttachment": 0, "anxiousAttachment": 0, "secureAttachment": 0, "observation": "...", "aiAnalysis": "..."}\
"""


def _format_observations(observations: list[SegmentObservation]) -> str:
    blocks = []

    for index, item in enumerate(observations, start=1):
        blocks.append(
            f"[구간 {index}]\n"
            f"주제: {item.topic}\n"
            f"말투: {item.tone}\n"
            f"감정: {item.emotion}\n"
            f"관계: {item.relationship}"
        )

    return "\n\n".join(blocks)


async def analyze(
    conversation: Conversation,
    statistics: ChatStatistics,
    *,
    provider: LLMProvider,
) -> ProfileAnalysis:
    """구간별로 관찰한 뒤 통계와 함께 종합한다.

    Raises:
        OutputContractError: LLM 응답이 형식을 따르지 않음.
        ProviderError: 그 밖의 호출 실패.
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
        observations.append(observation)

    user_content = "\n\n".join(
        [
            "[통계 지표]",
            format_statistics(statistics, conversation),
            "",
            "[구간별 관찰]",
            _format_observations(observations),
        ]
    )

    
    return await provider.generate_structured(
        instructions=_REDUCE_INSTRUCTIONS,
        user_content=user_content,
        output_model=ProfileAnalysis,
        temperature=temperature,
    )

def to_contract(
    analysis: ProfileAnalysis, statistics: ChatStatistics
) -> tuple[AnalysisProfile, AttachmentType, str, str]:
    """LLM 산출물을 계약 모델로 옮긴다.

    replySpeed 와 participationRate 는 규칙으로 확정한 값을 쓴다. LLM 은
    시각 연산과 비율 계산을 신뢰성 있게 수행하지 못하기 때문이다.
    """
    profile = AnalysisProfile(
        conversation_type=analysis.conversation_type,
        conversation_style_summary=analysis.conversation_style_summary,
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

    return profile, attachment, analysis.observation, analysis.ai_analysis