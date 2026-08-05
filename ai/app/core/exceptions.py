"""도메인 예외와 오류 매핑.

각 예외는 두 방향의 표현을 가진다.
- http_status: 동기 응답(거울자아)에서 사용
- analysis_error_code / stream_error_code: 계약 콜백·스트림에서 사용

예외 메시지에는 채팅 원문·prompt·키를 절대 담지 않는다. 상위 예외 정보가
필요하면 message 로 옮기지 말고 `raise ... from e` 로 연결한다.
"""

from app.schemas.analysis import (
    AnalysisErrorCode,
    AnalysisStatus,
    AnalysisStatusCallback,
)
from app.schemas.mirror import ErrorEvent, StreamErrorCode


class AIServiceError(Exception):
    """AI 서버 도메인 예외 베이스."""

    http_status: int = 500
    analysis_error_code: AnalysisErrorCode = AnalysisErrorCode.INTERNAL_ERROR
    stream_error_code: StreamErrorCode = StreamErrorCode.INTERNAL_ERROR
    message: str = "내부 오류가 발생했습니다"

    def __init__(self, message: str | None = None) -> None:
        if message is not None:
            self.message = message
        super().__init__(self.message)

    def to_status_callback(self, job_id: int, progress: int) -> AnalysisStatusCallback:
        return AnalysisStatusCallback(
            job_id=job_id,
            status=AnalysisStatus.FAILED,
            progress=progress,
            error_code=self.analysis_error_code,
            error_message=self.message,
        )

    def to_stream_event(self) -> ErrorEvent:
        return ErrorEvent(error_code=self.stream_error_code, message=self.message)


# --- 인증 ---


class UnauthorizedError(AIServiceError):
    http_status = 401
    message = "내부 인증에 실패했습니다"


# --- 입력 처리 단계 ---


class DecryptionError(AIServiceError):
    http_status = 422
    analysis_error_code = AnalysisErrorCode.DECRYPTION_FAILED
    message = "채팅 데이터를 복호화하지 못했습니다"


class ChatParseError(AIServiceError):
    http_status = 422
    analysis_error_code = AnalysisErrorCode.PARSE_FAILED
    message = "채팅 데이터를 해석하지 못했습니다"


class UnsupportedFormatError(AIServiceError):
    http_status = 415
    analysis_error_code = AnalysisErrorCode.UNSUPPORTED_FORMAT
    message = "지원하지 않는 채팅 형식입니다"


class FileTooLargeError(AIServiceError):
    http_status = 413
    analysis_error_code = AnalysisErrorCode.FILE_TOO_LARGE
    message = "허용 용량을 초과했습니다"


# --- 외부 의존 단계 ---


class ProviderError(AIServiceError):
    http_status = 502
    analysis_error_code = AnalysisErrorCode.LLM_FAILED
    stream_error_code = StreamErrorCode.LLM_FAILED
    message = "AI 응답 생성에 실패했습니다"


class ProviderTimeoutError(ProviderError):
    http_status = 503
    message = "AI 응답이 시간 내에 도착하지 않았습니다"


class ProviderRateLimitError(ProviderError):
    http_status = 429
    message = "요청이 일시적으로 몰려 처리하지 못했습니다"


class OutputContractError(ProviderError):
    message = "AI 응답이 정해진 형식을 따르지 않았습니다"


class RetrievalError(AIServiceError):
    http_status = 502
    analysis_error_code = AnalysisErrorCode.VECTOR_STORE_FAILED
    stream_error_code = StreamErrorCode.RETRIEVAL_FAILED
    message = "관련 대화를 불러오지 못했습니다"


# --- 인프라 ---


class InfraError(AIServiceError):
    http_status = 503
    message = "일시적으로 처리할 수 없습니다"


class VectorStoreError(InfraError):
    analysis_error_code = AnalysisErrorCode.VECTOR_STORE_FAILED
    message = "벡터 저장소 처리에 실패했습니다"


class KeyLoadError(AIServiceError):
    http_status = 500
    analysis_error_code = AnalysisErrorCode.DECRYPTION_FAILED
    message = "복호화 키를 불러오지 못했습니다"
