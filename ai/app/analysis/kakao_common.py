"""카카오톡 파서 공용 처리.

모바일과 PC 내보내기는 줄 형식만 다르고 그 뒤 처리는 같다. 미디어 치환어
판정, 12시간제 변환, 연속 줄 병합을 여기에 둔다.
"""

import logging
import re
from datetime import timedelta, timezone
from typing import Final

from app.analysis.models import Message

logger = logging.getLogger(__name__)

# 카카오톡 내보내기에는 타임존 정보가 없다. 한국 사용자 대상이므로 KST 로 본다
KST: Final = timezone(timedelta(hours=9))

# 내용 전체가 이것뿐이면 실제 발화가 아니므로 제외한다
_MEDIA_ONLY: Final[frozenset[str]] = frozenset(
    {
        "사진",
        "동영상",
        "음성메시지",
        "이모티콘",
        "삭제된 메시지입니다.",
        "삭제된 메시지입니다",
    }
)
_MEDIA_PREFIX_PATTERN: Final = re.compile(
    r"^(?:사진 \d+장|파일:|지도:|연락처:|샵검색:|일정:|투표:)"
)


def is_media_only(content: str) -> bool:
    return content in _MEDIA_ONLY or bool(_MEDIA_PREFIX_PATTERN.match(content))


def to_hour(meridiem: str, hour: int) -> int:
    """12 시간제를 24 시간제로 바꾼다.

    오전 12 시는 00 시, 오후 12 시는 12 시다. 이 두 경우를 놓치면 시각이
    12 시간씩 어긋나 응답 속도 계산이 크게 틀어진다.
    """
    if meridiem == "오전":
        return 0 if hour == 12 else hour
    return 12 if hour == 12 else hour + 12


class MessageAccumulator:
    """메시지를 모으면서 발신자 없는 줄을 직전 메시지에 잇는다.

    카카오톡은 줄바꿈이 든 메시지를 여러 줄로 내보내며, 두 번째 줄부터는
    시각도 발신자도 없다. 그래서 "직전 메시지의 연속"이라는 상태를 들고 가야
    한다. 이 상태 관리가 두 형식에서 동일하므로 여기 모아 둔다.
    """

    def __init__(self) -> None:
        self._messages: list[Message] = []
        self._pending: list[str] | None = None

    def add(self, message: Message) -> None:
        """메시지를 추가하고, 이후 발신자 없는 줄을 이 메시지의 연속으로 받는다."""
        self._flush()
        self._messages.append(message)
        self._pending = []

    def append_line(self, text: str) -> None:
        """직전 메시지의 이어지는 내용으로 받는다.

        연속 대상이 없으면(파일 앞머리, 미디어 메시지 직후) 버린다.
        """
        if self._pending is not None and text:
            self._pending.append(text)

    def break_run(self) -> None:
        """연속을 끊는다. 이후 발신자 없는 줄은 어디에도 붙지 않는다."""
        self._flush()
        self._pending = None

    def finish(self) -> tuple[Message, ...]:
        """시각 오름차순으로 정렬해 반환한다."""
        self.break_run()
        return tuple(sorted(self._messages, key=lambda m: m.sent_at))

    def _flush(self) -> None:
        if not self._messages or not self._pending:
            self._pending = None
            return

        last = self._messages[-1]
        self._messages[-1] = Message(
            sender=last.sender,
            content="\n".join([last.content, *self._pending]),
            sent_at=last.sent_at,
        )
        self._pending = None
