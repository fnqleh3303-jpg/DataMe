"""친구 AI 대화 입력 계약 모델.

contracts/ai-schemas/persona-chat-message.request.schema.json 에 대응한다.
응답은 거울자아와 같은 형식이므로 app.schemas.mirror 의 스트림 이벤트를
재사용한다.

relationIds 는 접근 가능한 데이터 경계이고 relationName 은 그 안에서의
톤과 태도를 정한다. 둘의 역할이 다르므로 함께 받는다.
"""

from typing import Final

from pydantic import Field

from app.schemas.base import Score, StrictModel
from app.schemas.mirror import HistoryItem

# relation_type 테이블의 ID 대응. 검색 결과에 관계명을 붙여 LLM 이 톤을
# 판단하게 한다.
#
# overall(1) 은 모든 관계의 평균 프로필을 뜻하며 대응하는 벡터가 존재하지
# 않는다. relationIds 에 포함돼도 매칭되는 청크가 없어 무시되는 것과 같다.
# overall 만 공개한 사용자는 성향만으로 대화하게 된다
RELATION_NAMES: Final[dict[int, str]] = {
    1: "종합",
    2: "친구",
    3: "연인",
    4: "가족",
    5: "동료",
    6: "기타",
}


def relation_name(relation_id: int) -> str:
    """관계 ID 를 이름으로 옮긴다. 모르는 값은 그대로 표기한다."""
    return RELATION_NAMES.get(relation_id, f"관계{relation_id}")


class PersonaSpectrum(StrictModel):
    stable_relationship: Score
    preference_energy: Score
    reaction: Score
    reply_speed: Score
    participation_rate: Score
    expression: Score


class Persona(StrictModel):
    conversation_type: str = Field(max_length=30)
    spectrum: PersonaSpectrum
    word_habits: list[str] = Field(default_factory=list)


class RelationContext(StrictModel):
    """방문자가 밝힌 관계. 자연어이므로 프롬프트에서 격리한다."""

    relation_name: str = Field(max_length=100)
    is_custom: bool


class VisitorContext(StrictModel):
    is_anonymous: bool
    display_name: str | None = Field(default=None, max_length=40)


class PersonaChatMessageRequest(StrictModel):
    """BE → AI 친구 AI 대화 요청."""

    user_message_id: int
    chat_id: int
    owner_id: int
    relation_ids: list[int] = Field(min_length=1)
    question: str = Field(min_length=1)
    relation: RelationContext
    visitor: VisitorContext
    persona: Persona
    history: list[HistoryItem] = Field(max_length=10)

