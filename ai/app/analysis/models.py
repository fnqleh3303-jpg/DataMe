"""파싱 결과 자료구조.

파서는 이 형태로 대화를 반환하고, 통계 집계는 이것만 입력으로 받는다.
원본 파일 형식(카카오톡 export 등)에 대한 지식은 파서 안에만 둔다.

1:1 대화와 단체 대화를 모두 다룬다. 참여자 수에 따라 기준값이 달라지는
지표가 있으므로 participant_count 를 통해 판단한다.
"""

from dataclasses import dataclass
from datetime import datetime
from functools import cached_property


@dataclass(frozen=True)
class Message:
    """대화 한 건.

    Attributes:
        sender: 발신자 표시명. 원본 파일에 적힌 이름을 그대로 쓴다.
        content: 발화 내용.
        sent_at: 발화 시각.
    """

    sender: str
    content: str
    sent_at: datetime


@dataclass(frozen=True)
class Conversation:
    """분석 대상 대화 전체.

    Attributes:
        owner_name: 분석 대상자의 표시명. 이 이름의 발화가 본인 것이다.
        messages: 시각 오름차순으로 정렬된 대화.
    """

    owner_name: str
    messages: tuple[Message, ...]

    @cached_property
    def senders(self) -> frozenset[str]:
        """대화에 등장한 모든 발신자."""
        return frozenset(m.sender for m in self.messages)

    @cached_property
    def participant_count(self) -> int:
        """본인을 포함한 참여자 수. 본인 발화만 있어도 최소 1이다."""
        return max(len(self.senders), 1)

    @property
    def is_group(self) -> bool:
        """단체 대화 여부. 참여자가 3명 이상이면 단체로 본다."""
        return self.participant_count >= 3

    @cached_property
    def own_messages(self) -> tuple[Message, ...]:
        return tuple(m for m in self.messages if m.sender == self.owner_name)

    @cached_property
    def other_messages(self) -> tuple[Message, ...]:
        return tuple(m for m in self.messages if m.sender != self.owner_name)

    @cached_property
    def other_names(self) -> frozenset[str]:
        """본인을 제외한 참여자 이름. wordCount 제외어로 사용한다."""
        return self.senders - {self.owner_name}
