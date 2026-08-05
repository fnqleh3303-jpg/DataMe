"""카카오톡 PC 내보내기 파서.

Windows/macOS 카카오톡의 "대화 내용 저장" 결과를 Conversation 으로 변환한다.

    서준이형 싸피 님과 카카오톡 대화
    저장한 날짜 : 2026-08-04 14:53:58

    --------------- 2026년 7월 5일 일요일 ---------------
    [서준이형 싸피] [오전 10:18] 사진
    [김준형] [오전 10:25] 난 방금 일어남

모바일과 달리 메시지 줄에 날짜가 없다. 날짜 구분선을 만날 때마다 현재
날짜를 갱신해 가며 파싱한다. 구분선보다 먼저 나온 메시지는 날짜를 특정할
수 없어 건너뛴다.

시스템 메시지도 모바일과 다르다. 대괄호 없는 평문이라 여러 줄 메시지의
두 번째 줄과 형태가 같다. 그래서 어미로 선별해 제외한다.
"""

import logging
import re
from datetime import date, datetime
from typing import Final

from app.analysis.kakao_common import KST, MessageAccumulator, is_media_only, to_hour
from app.analysis.models import Conversation, Message
from app.analysis.parser import ChatParser
from app.core.exceptions import ChatParseError

logger = logging.getLogger(__name__)

# [서준이형 싸피] [오전 10:18] 난 방금 일어남
_MESSAGE_PATTERN: Final = re.compile(
    r"^\[(?P<sender>[^\]]+)\]\s\[(?P<meridiem>오전|오후)\s"
    r"(?P<hour>\d{1,2}):(?P<minute>\d{2})\]\s*(?P<content>.*)$"
)

# --------------- 2026년 7월 5일 일요일 ---------------
_DATE_LINE_PATTERN: Final = re.compile(
    r"^-{3,}\s*(?P<year>\d{4})년\s*(?P<month>\d{1,2})월\s*(?P<day>\d{1,2})일"
)

# 저장한 날짜 : 2026-08-04 14:53:58
_HEADER_PATTERN: Final = re.compile(r"^저장한 날짜\s*:")

# 서준이형 싸피 님과 카카오톡 대화
_TITLE_PATTERN: Final = re.compile(r"님과 카카오톡 대화\s*$")

# 대괄호가 없어 여러 줄 메시지의 두 번째 줄과 형태가 같다. 어미로 선별한다.
# 정상 발화가 이 형태로 끝날 가능성은 낮지만, 오탐이 나면 그 줄이 직전
# 메시지에 붙지 못하고 버려진다
_SYSTEM_PATTERN: Final = re.compile(
    r"님이\s(?:.+님을\s)?(?:초대했습니다|들어왔습니다|나갔습니다|내보냈습니다)\.?$"
)


class PcKakaoParser(ChatParser):
    """카카오톡 PC 내보내기 텍스트를 파싱한다."""

    def parse(self, raw_text: str, *, owner_name: str) -> Conversation:
        accumulator = MessageAccumulator()
        current_date: date | None = None

        for line in raw_text.splitlines():
            stripped = line.strip()

            date_match = _DATE_LINE_PATTERN.match(stripped)

            if date_match is not None:
                current_date = self._to_date(date_match)
                # 날짜가 바뀌면 연속을 끊는다. 구분선 다음 줄이 어제 마지막
                # 메시지의 이어지는 내용일 수는 없다
                accumulator.break_run()
                continue

            match = _MESSAGE_PATTERN.match(stripped)

            if match is not None:
                self._consume(match, accumulator, on_date=current_date)
                continue

            if self._is_skippable(stripped):
                continue

            accumulator.append_line(stripped)

        messages = accumulator.finish()

        if not messages:
            logger.warning("파싱된 메시지가 없습니다")
            raise ChatParseError()

        return Conversation(owner_name=owner_name, messages=messages)

    def _consume(
        self,
        match: re.Match[str],
        accumulator: MessageAccumulator,
        *,
        on_date: date | None,
    ) -> None:
        if on_date is None:
            logger.warning("날짜 구분선보다 먼저 나온 메시지를 건너뜁니다")
            accumulator.break_run()
            return

        message = self._build(match, on_date=on_date)

        if message is None:
            accumulator.break_run()
            return

        accumulator.add(message)

    def _is_skippable(self, line: str) -> bool:
        if not line:
            return True
        if _HEADER_PATTERN.match(line) or _TITLE_PATTERN.search(line):
            return True
        return bool(_SYSTEM_PATTERN.search(line))

    def _to_date(self, match: re.Match[str]) -> date | None:
        try:
            return date(
                int(match.group("year")),
                int(match.group("month")),
                int(match.group("day")),
            )
        except ValueError:
            logger.warning("날짜 구분선을 해석할 수 없습니다")
            return None

    def _build(self, match: re.Match[str], *, on_date: date) -> Message | None:
        content = match.group("content").strip()

        if not content or is_media_only(content):
            return None

        try:
            sent_at = datetime(
                year=on_date.year,
                month=on_date.month,
                day=on_date.day,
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
