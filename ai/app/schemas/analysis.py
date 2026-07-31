"""분석 파이프라인 입출력 계약 모델.

contracts/ai-schemas/ 의 아래 JSON Schema 3종에 대응한다.
- analysis-queue-message.schema.json
- analysis-status-callback.schema.json
- analysis-result-callback.schema.json
"""

from enum import Enum
from uuid import UUID

from pydantic import Field, model_validator

from app.schemas.base import NonNeutralScore, Score, StrictModel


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
    """성향 5축은 중립값 50을 허용하지 않는다."""

    conversation_type: str = Field(max_length=30)
    conversation_style_summary: str = Field(max_length=100)
    preference_energy: NonNeutralScore
    reaction: NonNeutralScore
    reply_speed: NonNeutralScore
    participation_rate: NonNeutralScore
    expression: NonNeutralScore


class AttachmentType(StrictModel):
    """애착 유형 3분할. 합계 제약은 두지 않는다."""

    avoidant_attachment: Score
    anxious_attachment: Score
    secure_attachment: Score


class WordAnalysis(StrictModel):
    question_rate: Score
    empathy_day_avg: int = Field(ge=0)
    lmao_rate: Score
    lol_rate: Score
    observation: str = Field(max_length=50)
    ai_analysis: str = Field(max_length=50)


class WordCountItem(StrictModel):
    word: str = Field(min_length=1, max_length=10)
    count: int = Field(ge=0)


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
    attachment_type: AttachmentType
    word_analysis: WordAnalysis
    word_count: list[WordCountItem]
    encrypted_items: list[EncryptedItem]
    source_deleted: bool