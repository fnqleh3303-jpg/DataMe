"""카카오톡 모바일 내보내기 파서.

Android/iOS 카카오톡의 "대화 내용 내보내기" 결과를 Conversation 으로 변환한다.

    Talk_2026.7.19 23:04-1.txt
    저장한 날짜 : 2026. 7. 20. 오후 3:08

    2024년 8월 16일 금요일
    2024. 8. 16. 오후 3:28: 지형선님이 김민서님을 초대했습니다.
    2024. 8. 16. 오후 3:28, 지형선 : 호호

줄마다 날짜가 붙어 있어 상태 없이 파싱된다. 시스템 메시지는 발신자 없이
`날짜: 내용` 이고 일반 메시지는 `날짜, 발신자 : 내용` 이다. 쉼표 유무로
구분한다. 시스템 메시지를 걸러내지 않으면 참여자 목록이 오염되어 단체 대화
판정과 참여율 계산이 틀어진다.
"""

import logging
import re
from datetime import datetime
from typing import Final

from app.analysis.kakao_common import KST, MessageAccumulator, is_media_only, to_hour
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

# Talk_2026.7.19 23:04-1.txt / 저장한 날짜 : 2026. 7. 20. 오후 3:08
_HEADER_PATTERN: Final = re.compile(r"^저장한 날짜\s*:|^Talk_")


class MobileKakaoParser(ChatParser):
    """카카오톡 모바일 내보내기 텍스트를 파싱한다."""

    def parse(self, raw_text: str, *, owner_name: str) -> Conversation:
        accumulator = MessageAccumulator()

        for line in raw_text.splitlines():
            stripped = line.strip()

            if self._is_skippable(stripped):
                continue

            match = _MESSAGE_PATTERN.match(stripped)

            if match is None:
                # 날짜로 시작하지 않는 줄은 직전 메시지의 이어지는 내용이다
                accumulator.append_line(stripped)
                continue

            message = self._build(match)

            if message is None:
                accumulator.break_run()
                continue

            accumulator.add(message)

        messages = accumulator.finish()

        if not messages:
            logger.warning("파싱된 메시지가 없습니다")
            raise ChatParseError()

        return Conversation(owner_name=owner_name, messages=messages)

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

        if not content or is_media_only(content):
            return None

        try:
            sent_at = datetime(
                year=int(match.group("year")),
                month=int(match.group("month")),
                day=int(match.group("day")),
                hour=to_hour(match.group("meridiem"), int(match.group("hour"))),
                minute=int(match.group("minute")),
                tzinfo=KST,
            )
        except ValueError:
            logger.warning("시각을 해석할 수 없는 줄을 건너뜁니다")
            return None

        return Message(
            sender=match.group("sender").strip(), content=content, sent_at=sent_at
        )
