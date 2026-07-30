"""거울자아 대화 입출력 계약 모델.

contracts/ai-schemas/ 의 아래 JSON Schema 2종에 대응한다.
- mirror-chat-message.request.schema.json
- mirror-chat-message.stream-event.schema.json
"""

from enum import Enum
from typing import Annotated, Literal

from pydantic import Field, TypeAdapter

from app.schemas.base import Score, StrictModel


class MessageRole(str, Enum):
    USER = "user"
    AI = "ai"


class StreamErrorCode(str, Enum):
    LLM_FAILED = "LLM_FAILED"
    RETRIEVAL_FAILED = "RETRIEVAL_FAILED"
    INTERNAL_ERROR = "INTERNAL_ERROR"


class ProfileScores(StrictModel):
    stable_relationship: Score
    preference_energy: Score
    reaction: Score
    reply_speed: Score
    participation_rate: Score
    expression: Score


class MirrorProfile(StrictModel):
    ai_summary: str = Field(max_length=30)
    scores: ProfileScores
    style_samples: list[str] = Field(default_factory=list)
    word_habits: list[str] = Field(default_factory=list)


class HistoryItem(StrictModel):
    role: MessageRole
    content: str


class RetrievalOption(StrictModel):
    top_k: int = Field(ge=1, le=20)


class MirrorChatMessageRequest(StrictModel):
    """BE → AI 거울자아 질문 요청."""

    chat_id: int
    user_id: int
    question: str = Field(min_length=1)
    profile: MirrorProfile
    history: list[HistoryItem] = Field(max_length=10)
    retrieval: RetrievalOption


class TokenEvent(StrictModel):
    type: Literal["token"] = "token"
    delta: str


class Usage(StrictModel):
    input: int = Field(ge=0)
    output: int = Field(ge=0)


class DoneEvent(StrictModel):
    type: Literal["done"] = "done"
    content: str
    usage: Usage


class ErrorEvent(StrictModel):
    type: Literal["error"] = "error"
    error_code: StreamErrorCode
    message: str


MirrorChatStreamEvent = Annotated[
    TokenEvent | DoneEvent | ErrorEvent,
    Field(discriminator="type"),
]

stream_event_adapter: TypeAdapter[TokenEvent | DoneEvent | ErrorEvent] = TypeAdapter(
    MirrorChatStreamEvent
)