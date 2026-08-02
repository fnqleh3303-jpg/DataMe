"""카카오톡 PC 내보내기 파서.

Windows 카카오톡의 "대화 내보내기" 결과를 Conversation 으로 변환한다.

형식은 아래와 같다.

    Talk_2026.7.19 23:04-1.txt
    저장한 날짜 : 2026. 7. 20. 오후 3:08

    2024년 8월 16일 금요일
    2024. 8. 16. 오후 3:28: 지형선님이 김민서님을 초대했습니다.
    2024. 8. 16. 오후 3:28, 지형선 : 호호

시스템 메시지는 발신자 없이 `날짜: 내용` 이고 일반 메시지는 `날짜, 발신자 : 내용`
이다. 쉼표 유무로 구분한다. 시스템 메시지를 걸러내지 않으면 참여자 목록이
오염되어 단체 대화 판정과 참여율 계산이 틀어진다.
"""

import logging
import re
from datetime import datetime, timedelta, timezone
from typing import Final

from app.analysis.models import Conversation, Message
from app.analysis.parser import ChatParser
from app.core.exceptions import ChatParseError

logger = logging.getLogger(__name__)

# 2024. 8. 16. 오후 3:28, 지형선 : 호호
_MESSAGE_PATTERN: Final = re.compile(
    r"^(?P<year>\d{4})\.\s*(?P<month>\d{1,2})\.\s*(?P<day>\d{1,2})\.\s*"
    r"(?P<meridiem>오전|오후)\s*(?P<hour>\d{1,2}):(?P<minute>\d{2}),\s*"
    r"(?P<sender>.+?)\s*:\s*(?P<content>.*)$"
)

# 2024. 8. 16. 오후 3:28: 지형선님이 김민서님을 초대했습니다.
_SYSTEM_PATTERN: Final = re.compile(
    r"^\d{4}\.\s*\d{1,2}\.\s*\d{1,2}\.\s*(?:오전|오후)\s*\d{1,2}:\d{2}:\s"
)

# 2024년 8월 16일 금요일
_DATE_LINE_PATTERN: Final = re.compile(r"^\d{4}년 \d{1,2}월 \d{1,2}일")

# 저장한 날짜 : 2026. 7. 20. 오후 3:08
_HEADER_PATTERN: Final = re.compile(r"^저장한 날짜\s*:")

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

# 카카오톡 내보내기에는 타임존 정보가 없다. 한국 사용자 대상이므로 KST 로 본다
_KST: Final = timezone(timedelta(hours=9))

def _is_media_only(content: str) -> bool:
    return content in _MEDIA_ONLY or bool(_MEDIA_PREFIX_PATTERN.match(content))


def _to_hour(meridiem: str, hour: int) -> int:
    """12 시간제를 24 시간제로 바꾼다.

    오전 12 시는 00 시, 오후 12 시는 12 시다. 이 두 경우를 놓치면 시각이
    12 시간씩 어긋나 응답 속도 계산이 크게 틀어진다.
    """
    if meridiem == "오전":
        return 0 if hour == 12 else hour
    return 12 if hour == 12 else hour + 12


class KakaoChatParser(ChatParser):
    """카카오톡 PC 내보내기 텍스트를 파싱한다."""

    def parse(self, raw_text: str, *, owner_name: str) -> Conversation:
        messages: list[Message] = []
        pending: list[str] | None = None
        last_index: int | None = None

        for line in raw_text.splitlines():
            stripped = line.strip()

            if self._is_skippable(stripped):
                continue

            match = _MESSAGE_PATTERN.match(stripped)

            if match is None:
                # 날짜로 시작하지 않는 줄은 직전 메시지의 이어지는 내용이다
                if pending is not None and stripped:
                    pending.append(stripped)
                continue

            if pending is not None and last_index is not None:
                messages[last_index] = self._joined(messages[last_index], pending)

            message = self._build(match)

            if message is None:
                pending = None
                last_index = None
                continue

            messages.append(message)
            last_index = len(messages) - 1
            pending = []

        if pending is not None and last_index is not None:
            messages[last_index] = self._joined(messages[last_index], pending)

        if not messages:
            logger.warning("파싱된 메시지가 없습니다")
            raise ChatParseError()

        messages.sort(key=lambda m: m.sent_at)

        return Conversation(owner_name=owner_name, messages=tuple(messages))

    def _is_skippable(self, line: str) -> bool:
        if not line:
            return True
        if _HEADER_PATTERN.match(line):
            return True
        if _DATE_LINE_PATTERN.match(line):
            return True
        return bool(_SYSTEM_PATTERN.match(line))

    def _build(self, match: re.Match[str]) -> Message | None:
        content = match.group("content").strip()

        if not content or _is_media_only(content):
            return None

        try:
            sent_at = datetime(
                year=int(match.group("year")),
                month=int(match.group("month")),
                day=int(match.group("day")),
                hour=_to_hour(match.group("meridiem"), int(match.group("hour"))),
                minute=int(match.group("minute")),
                tzinfo=_KST,
            )
        except ValueError:
            logger.warning("시각을 해석할 수 없는 줄을 건너뜁니다")
            return None

        return Message(
            sender=match.group("sender").strip(), content=content, sent_at=sent_at
        )

    def _joined(self, message: Message, extra_lines: list[str]) -> Message:
        if not extra_lines:
            return message

        return Message(
            sender=message.sender,
            content="\n".join([message.content, *extra_lines]),
            sent_at=message.sent_at,
        )