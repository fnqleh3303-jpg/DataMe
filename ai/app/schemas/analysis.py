"""분석 파이프라인 입출력 계약 모델.

contracts/ai-schemas/ 의 아래 JSON Schema 3종에 대응한다.
- analysis-queue-message.schema.json
- analysis-status-callback.schema.json
- analysis-result-callback.schema.json
"""

from enum import Enum
from typing import Annotated
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, model_validator
from pydantic.alias_generators import to_camel


class StrictModel(BaseModel):
    """JSON Schema 의 additionalProperties: false 에 대응하는 공통 베이스."""

    model_config = ConfigDict(
        alias_generator=to_camel,
        populate_by_name=True,
        extra="forbid",
    )


Score = Annotated[int, Field(ge=0, le=100)]


class AnalysisStatus(str, Enum):
    VALIDATING = "VALIDATING"
    PARSING = "PARSING"
    ANALYZING = "ANALYZING"
    REVIEW_REQUIRED = "REVIEW_REQUIRED"
    FAILED = "FAILED"


class AnalysisErrorCode(str, Enum):
    DECRYPTION_FAILED = "DECRYPTION_FAILED"
    PARSE_FAILED = "PARSE_FAILED"
    UNSUPPORTED_FORMAT = "UNSUPPORTED_FORMAT"
    FILE_TOO_LARGE = "FILE_TOO_LARGE"
    LLM_FAILED = "LLM_FAILED"
    VECTOR_STORE_FAILED = "VECTOR_STORE_FAILED"
    INTERNAL_ERROR = "INTERNAL_ERROR"


class ConversationRole(str, Enum):
    MOOD_MAKER = "분위기 메이커"
    LISTENER = "리스너"
    PLANNER = "약속 추진자"
    MEDIATOR = "갈등 중재자"
    INFORMER = "정보전달자"
    OBSERVER = "관전자"


class EncryptedSourceType(str, Enum):
    KNOWLEDGE = "knowledge"
    TALK = "talk"


class AnalysisQueueMessage(StrictModel):
    """BE → AI 분석 작업 투입 메시지."""

    job_id: int
    user_id: int
    relation_id: int
    owner_name: str


class AnalysisStatusCallback(StrictModel):
    """AI → BE 분석 진행 상태 콜백."""

    job_id: int
    status: AnalysisStatus
    progress: Score
    error_code: AnalysisErrorCode | None = None
    error_message: str | None = None

    @model_validator(mode="after")
    def _validate_error_fields(self) -> "AnalysisStatusCallback":
        provided = self.model_fields_set & {"error_code", "error_message"}
        if self.status is AnalysisStatus.FAILED:
            if provided != {"error_code", "error_message"}:
                raise ValueError(
                    "status 가 FAILED 이면 errorCode 와 errorMessage 는 필수입니다"
                )
        elif provided:
            raise ValueError(
                "status 가 FAILED 가 아니면 errorCode 와 errorMessage 를 포함할 수 없습니다"
            )
        return self


class AnalysisProfile(StrictModel):
    ai_summary: str = Field(max_length=30)
    role: ConversationRole
    stable_relationship: Score
    preference_energy: Score
    reaction: Score
    reply_speed: Score
    participation_rate: Score
    expression: Score
    completeness: Score


class WordAnalysis(StrictModel):
    question_rate: Score
    empathy_day_avg: int = Field(ge=0)
    lmao_rate: Score
    lol_rate: Score
    observation: str = Field(max_length=50)
    ai_analysis: str = Field(max_length=50)


class EncryptedItem(StrictModel):
    content_ref: UUID
    source_type: EncryptedSourceType
    ciphertext: str
    iv: str
    aad: str


class AnalysisResultCallback(StrictModel):
    """AI → BE 분석 결과 콜백."""

    job_id: int
    user_id: int
    relation_id: int
    profile: AnalysisProfile
    word_analysis: WordAnalysis
    encrypted_items: list[EncryptedItem]
    source_deleted: bool