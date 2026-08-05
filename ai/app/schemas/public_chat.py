"""공개 대화 제목·요약 계약 모델.

contracts/ai-schemas/public-chat-summary.request.schema.json 에 대응한다.
응답은 계약 스키마 파일을 두지 않고 이 모듈의 모델과 swagger 로 관리한다.

GeneratedSummary 와 PublicChatSummaryResponse 를 분리한 이유가 핵심이다.
LLM 출력 모델에 길이 상한을 걸면 초과가 곧 OutputContractError(502)가 되고,
BE 는 재시도하지 않으므로 그 공개 대화는 초안 제목으로 굳는다. 그래서 생성은
느슨하게 받고 상한은 라우터에서 절단으로 맞춘다.
"""

from typing import Final

from pydantic import Field

from app.schemas.base import StrictModel
from app.schemas.mirror import MessageRole

TITLE_MAX_LENGTH: Final = 40
SUMMARY_MAX_LENGTH: Final = 120


class SummaryMessage(StrictModel):
    """공개 범위 스냅샷의 메시지 한 건."""

    role: MessageRole
    content: str = Field(min_length=1)


class SummaryRelation(StrictModel):
    """방문자가 밝힌 관계. 제목 어조 결정에만 쓴다.

    isCustom 은 받지 않는다. 프리셋인지 자연어인지에 따라 어조를 달리할
    근거가 없고, relationName 문자열이 이미 판단 재료를 담고 있다.
    """

    relation_name: str = Field(min_length=1, max_length=100)


class SummaryVisitor(StrictModel):
    """방문자 표기 정책. PublicRequestEntity.isAnonymous 를 받는다."""

    is_anonymous: bool


class PublicChatSummaryRequest(StrictModel):
    """BE → AI 공개 대화 제목·요약 생성 요청."""

    public_request_id: int = Field(ge=1)
    chat_id: int = Field(ge=1)
    relation: SummaryRelation
    visitor: SummaryVisitor
    messages: list[SummaryMessage] = Field(min_length=1, max_length=200)


class GeneratedSummary(StrictModel):
    """LLM 구조화 출력. 길이 상한을 걸지 않는다."""

    title: str
    summary: str


class PublicChatSummaryResponse(StrictModel):
    """AI → BE 응답. 길이 제약은 AI 가 지키는 보장이다."""

    public_request_id: int = Field(ge=1)
    title: str = Field(min_length=1, max_length=TITLE_MAX_LENGTH)
    summary: str = Field(min_length=1, max_length=SUMMARY_MAX_LENGTH)