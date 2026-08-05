"""카카오톡 내보내기 파서 진입점.

모바일과 PC 내보내기는 형식이 전혀 다르다. 첫 줄로 어느 쪽인지 판별해
전용 파서에 위임한다.

    모바일: Talk_2026.7.19 23:04-1.txt
    PC:     서준이형 싸피 님과 카카오톡 대화

판별하지 못하면 ChatParseError 를 올린다. 추측해서 파싱하면 메시지 대부분이
연속 줄로 뭉개진 채 "성공"으로 넘어가 잘못된 분석 결과가 나가기 때문이다.
"""

import logging
import re
from typing import Final

from app.analysis.kakao_mobile_parser import MobileKakaoParser
from app.analysis.kakao_pc_parser import PcKakaoParser
from app.analysis.models import Conversation
from app.analysis.parser import ChatParser
from app.core.exceptions import ChatParseError

logger = logging.getLogger(__name__)

# Talk_2026.7.19 23:04-1.txt
_MOBILE_HEADER: Final = re.compile(r"^Talk_\d{4}\.\d{1,2}\.\d{1,2}")

# 서준이형 싸피 님과 카카오톡 대화
_PC_HEADER: Final = re.compile(r"^.+\s님과 카카오톡 대화\s*$")


class KakaoChatParser(ChatParser):
    """첫 줄로 형식을 판별해 전용 파서에 위임한다."""

    def parse(self, raw_text: str, *, owner_name: str) -> Conversation:
        return self._select(raw_text).parse(raw_text, owner_name=owner_name)

    def _select(self, raw_text: str) -> ChatParser:
        first_line = _first_content_line(raw_text)

        if _MOBILE_HEADER.match(first_line):
            return MobileKakaoParser()

        if _PC_HEADER.match(first_line):
            return PcKakaoParser()

        logger.warning("카카오톡 내보내기 형식을 판별할 수 없습니다")
        raise ChatParseError()


def _first_content_line(raw_text: str) -> str:
    """앞머리의 BOM 과 빈 줄을 건너뛴 첫 줄."""
    for line in raw_text.lstrip("\ufeff").splitlines():
        stripped = line.strip()

        if stripped:
            return stripped

    return ""
