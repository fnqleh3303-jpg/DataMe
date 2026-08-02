"""LLM provider 추상 인터페이스.

상위 모듈(분석·거울자아)이 특정 SDK에 의존하지 않도록 호출 경로를 이 계층으로
격리한다. 구현체는 SDK 예외를 app.core.exceptions 의 도메인 예외로 변환해
올려보내며, 예외 메시지에 prompt·채팅 원문·API 키를 담지 않는다.
"""

from abc import ABC, abstractmethod
from collections.abc import AsyncIterator
from dataclasses import dataclass
from typing import TypeVar

from pydantic import BaseModel

ModelT = TypeVar("ModelT", bound=BaseModel)


@dataclass(frozen=True)
class TokenUsage:
    """토큰 사용량. 계약의 stream-event done.usage 에 대응한다."""

    input: int
    output: int


@dataclass(frozen=True)
class TextChunk:
    """스트리밍 중 생성된 조각."""

    delta: str


@dataclass(frozen=True)
class StreamEnd:
    """스트림 정상 종료. 누적 전문과 사용량을 담는다."""

    content: str
    usage: TokenUsage


ProviderStreamChunk = TextChunk | StreamEnd


class LLMProvider(ABC):
    """LLM 호출 인터페이스.

    오류는 반환값이 아니라 예외로 전달한다. 스트림 도중 실패도 마찬가지이며,
    계약의 error 이벤트로 변환하는 책임은 상위 계층에 있다.
    """

    @abstractmethod
    async def generate_structured(
        self,
        *,
        instructions: str,
        user_content: str,
        output_model: type[ModelT],
        temperature: float | None = None,
    ) -> ModelT:
        """구조화 응답을 생성한다.

        Args:
            instructions: 역할·규칙 지시문.
            user_content: 분석 대상 입력.
            output_model: 응답을 검증할 Pydantic 모델.

        Returns:
            output_model 로 검증된 인스턴스.

        Raises:
            ProviderTimeoutError: 제한 시간 내 응답 미도착.
            ProviderRateLimitError: 요청 한도 초과.
            OutputContractError: 응답이 output_model 을 만족하지 않음.
            ProviderError: 그 밖의 provider 오류.

        temperature: 
            응답 다양성. 낮을수록 결정적이다. 미지정 시 모델 기본값.    
        """

    @abstractmethod
    def stream_text(
        self,
        *,
        instructions: str,
        user_content: str,
    ) -> AsyncIterator[ProviderStreamChunk]:
        """텍스트 응답을 스트리밍한다.

        TextChunk 를 0회 이상 내보낸 뒤 StreamEnd 로 종료한다. 실패 시에는
        StreamEnd 대신 예외가 발생한다.

        Raises:
            ProviderTimeoutError: 제한 시간 내 응답 미도착.
            ProviderRateLimitError: 요청 한도 초과.
            ProviderError: 그 밖의 provider 오류.
        """