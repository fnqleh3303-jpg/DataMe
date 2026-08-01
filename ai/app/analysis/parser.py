"""채팅 파서 인터페이스.

원본 파일 형식에 대한 지식은 구현체 안에만 둔다. 통계 집계는 Conversation
만 알면 되므로 형식이 늘어나도 영향받지 않는다.

카카오톡 export 파서 본체는 실제 샘플 확보 후 별도 작업으로 구현한다.
"""

from abc import ABC, abstractmethod

from app.analysis.models import Conversation, Message


class ChatParser(ABC):
    """채팅 원문을 Conversation 으로 변환한다."""

    @abstractmethod
    def parse(self, raw_text: str, *, owner_name: str) -> Conversation:
        """원문을 파싱한다.

        구현체는 다음을 보장해야 한다.
        - messages 는 sent_at 오름차순으로 정렬한다.
        - 입퇴장 안내 등 시스템 메시지는 제외한다. senders 가 오염되면
          참여자 수 판정이 틀어지기 때문이다.
        - 발신자를 특정할 수 없는 줄은 직전 메시지의 연속으로 잇는다.

        Args:
            raw_text: 복호화된 채팅 원문.
            owner_name: 분석 대상자의 표시명.

        Returns:
            시각 오름차순으로 정렬된 대화.

        Raises:
            ChatParseError: 형식을 해석할 수 없는 경우.
        """


class FakeChatParser(ChatParser):
    """테스트용 파서. 미리 지정한 결과를 그대로 돌려준다."""

    def __init__(self, messages: tuple[Message, ...] = ()) -> None:
        self._messages = messages
        self.calls: list[str] = []

    def parse(self, raw_text: str, *, owner_name: str) -> Conversation:
        self.calls.append(raw_text)
        return Conversation(owner_name=owner_name, messages=self._messages)