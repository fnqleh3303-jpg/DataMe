"""카카오톡 내보내기 형식 판별 검증."""

from pathlib import Path

import pytest

from app.analysis.kakao_mobile_parser import MobileKakaoParser
from app.analysis.kakao_parser import KakaoChatParser
from app.analysis.kakao_pc_parser import PcKakaoParser
from app.analysis.parser import ChatParser
from app.core.exceptions import ChatParseError

FIXTURES = Path(__file__).resolve().parent / "fixtures"
OWNER = "한지우"


def _read(filename: str) -> str:
    return (FIXTURES / filename).read_text(encoding="utf-8")


def test_인터페이스를_따른다() -> None:
    assert issubclass(KakaoChatParser, ChatParser)


@pytest.mark.parametrize(
    ("filename", "expected_count"),
    [("kakao-sample.txt", 12), ("kakao-pc-sample.txt", 13)],
)
def test_두_형식_모두_파싱된다(filename: str, expected_count: int) -> None:
    conversation = KakaoChatParser().parse(_read(filename), owner_name=OWNER)

    assert len(conversation.messages) == expected_count


@pytest.mark.parametrize(
    ("filename", "parser"),
    [
        ("kakao-sample.txt", MobileKakaoParser()),
        ("kakao-pc-sample.txt", PcKakaoParser()),
    ],
)
def test_전용_파서와_결과가_같다(filename: str, parser: ChatParser) -> None:
    """판별만 하고 파싱은 그대로 위임한다."""
    raw = _read(filename)

    assert KakaoChatParser().parse(raw, owner_name=OWNER) == parser.parse(
        raw, owner_name=OWNER
    )


def test_앞머리_빈_줄과_BOM_을_건너뛴다() -> None:
    raw = "\ufeff\n\n" + _read("kakao-sample.txt")

    assert len(KakaoChatParser().parse(raw, owner_name=OWNER).messages) == 12


@pytest.mark.parametrize(
    "raw",
    [
        "",
        "   \n\n",
        "2026-01-01 10:00 한지우: 안녕",
        "카카오톡 대화\n[한지우] [오전 10:00] 안녕",
        "2026. 1. 1. 오전 10:00, 한지우 : 안녕",  # 헤더 없는 모바일 조각
        "[한지우] [오전 10:00] 안녕",  # 헤더 없는 PC 조각
    ],
)
def test_판별_실패는_ChatParseError(raw: str) -> None:
    """추측해서 파싱하면 대부분이 연속 줄로 뭉개진 채 성공으로 넘어간다."""
    with pytest.raises(ChatParseError):
        KakaoChatParser().parse(raw, owner_name=OWNER)
