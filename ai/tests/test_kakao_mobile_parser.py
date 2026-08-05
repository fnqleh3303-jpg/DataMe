"""카카오톡 모바일 파서 검증."""

from pathlib import Path

import pytest

from app.analysis.kakao_mobile_parser import MobileKakaoParser
from app.analysis.models import Conversation
from app.analysis.parser import ChatParser
from app.core.exceptions import ChatParseError

SAMPLE_PATH = Path(__file__).resolve().parent / "fixtures" / "kakao-sample.txt"
OWNER = "한지우"


@pytest.fixture(scope="module")
def sample() -> Conversation:
    raw = SAMPLE_PATH.read_text(encoding="utf-8")
    return MobileKakaoParser().parse(raw, owner_name=OWNER)


def _parse(text: str, owner: str = OWNER) -> Conversation:
    return MobileKakaoParser().parse(text, owner_name=owner)


def _line(date: str, meridiem: str, time: str, sender: str, content: str) -> str:
    return f"{date} {meridiem} {time}, {sender} : {content}"


# --- 인터페이스 ---


def test_인터페이스를_따른다() -> None:
    assert issubclass(MobileKakaoParser, ChatParser)


# --- 샘플 전체 ---


def test_샘플_파싱(sample: Conversation) -> None:
    assert len(sample.messages) == 12
    assert sample.senders == frozenset({"한지우", "최민준", "박서연"})
    assert sample.is_group


def test_시각_오름차순(sample: Conversation) -> None:
    times = [m.sent_at for m in sample.messages]

    assert times == sorted(times)


def test_본인_발화_분리(sample: Conversation) -> None:
    assert all(m.sender == OWNER for m in sample.own_messages)
    assert all(m.sender != OWNER for m in sample.other_messages)


# --- 12시간제 변환 ---


@pytest.mark.parametrize(
    ("meridiem", "time", "expected_hour"),
    [
        ("오전", "12:00", 0),  # 자정
        ("오전", "12:30", 0),
        ("오전", "9:15", 9),
        ("오후", "12:00", 12),  # 정오
        ("오후", "12:30", 12),
        ("오후", "3:28", 15),
        ("오후", "11:52", 23),
    ],
)
def test_시간_변환(meridiem: str, time: str, expected_hour: int) -> None:
    """오전 12 시는 00 시, 오후 12 시는 12 시다."""
    text = _line("2026. 1. 1.", meridiem, time, OWNER, "테스트")

    assert _parse(text).messages[0].sent_at.hour == expected_hour


def test_샘플의_자정과_정오(sample: Conversation) -> None:
    hours = {
        (m.sent_at.month, m.sent_at.day, m.content): m.sent_at.hour
        for m in sample.messages
    }

    assert hours[(1, 1, "새해 복 많이 받아")] == 0
    assert hours[(1, 1, "점심 뭐 먹지")] == 12


# --- 시스템 메시지 ---


def test_시스템_메시지_제외() -> None:
    """참여자 목록이 오염되면 단체 대화 판정과 참여율이 틀어진다."""
    text = "\n".join(
        [
            "2026. 1. 1. 오후 3:28: 한지우님이 박서연님을 초대했습니다.",
            "2026. 1. 2. 오후 2:00: 박서연님이 나갔습니다.",
            _line("2026. 1. 1.", "오후", "3:30", OWNER, "안녕"),
        ]
    )

    conversation = _parse(text)

    assert len(conversation.messages) == 1
    assert conversation.senders == frozenset({OWNER})


def test_헤더와_날짜_구분선_제외() -> None:
    text = "\n".join(
        [
            "Talk_2026.1.15 09:30-1.txt",
            "저장한 날짜 : 2026. 1. 15. 오전 9:30",
            "",
            "2026년 1월 1일 목요일",
            _line("2026. 1. 1.", "오전", "10:00", OWNER, "안녕"),
        ]
    )

    assert len(_parse(text).messages) == 1


# --- 여러 줄 메시지 ---


def test_여러_줄_메시지_연결() -> None:
    text = "\n".join(
        [
            _line("2026. 1. 1.", "오전", "10:00", OWNER, "첫째 줄"),
            "둘째 줄",
            "셋째 줄",
            _line("2026. 1. 1.", "오전", "10:05", OWNER, "다음 메시지"),
        ]
    )

    messages = _parse(text).messages

    assert len(messages) == 2
    assert messages[0].content == "첫째 줄\n둘째 줄\n셋째 줄"
    assert messages[1].content == "다음 메시지"


def test_마지막_메시지도_연결된다() -> None:
    text = "\n".join(
        [
            _line("2026. 1. 1.", "오전", "10:00", OWNER, "첫째 줄"),
            "둘째 줄",
        ]
    )

    assert _parse(text).messages[0].content == "첫째 줄\n둘째 줄"


def test_샘플의_여러_줄_메시지(sample: Conversation) -> None:
    multiline = [m for m in sample.messages if "\n" in m.content]

    assert len(multiline) == 1
    assert multiline[0].content.startswith("아니 근데 진짜")
    assert multiline[0].content.count("\n") == 2


# --- 미디어 치환어 ---


@pytest.mark.parametrize(
    "content",
    [
        "사진",
        "사진 3장",
        "동영상",
        "음성메시지",
        "이모티콘",
        "삭제된 메시지입니다.",
        "파일: 회의록.pdf",
        "지도: 강남역",
        "연락처: 홍길동",
    ],
)
def test_미디어_치환어_제외(content: str) -> None:
    """실제 발화가 아니므로 말투 분석 대상이 아니다."""
    text = "\n".join(
        [
            _line("2026. 1. 1.", "오전", "10:00", OWNER, content),
            _line("2026. 1. 1.", "오전", "10:01", OWNER, "실제 발화"),
        ]
    )

    messages = _parse(text).messages

    assert len(messages) == 1
    assert messages[0].content == "실제 발화"


def test_문장_속_미디어_단어는_남긴다() -> None:
    """내용 전체가 치환어일 때만 제외한다."""
    text = _line("2026. 1. 1.", "오전", "10:00", OWNER, "사진 봤어?")

    assert _parse(text).messages[0].content == "사진 봤어?"


# --- 실패 처리 ---


def test_빈_입력은_실패() -> None:
    with pytest.raises(ChatParseError):
        _parse("")


def test_형식이_다르면_실패() -> None:
    with pytest.raises(ChatParseError):
        _parse("2026-01-01 10:00 한지우: 안녕\n[한지우] [오전 10:00] 안녕")


def test_시스템_메시지만_있으면_실패() -> None:
    with pytest.raises(ChatParseError):
        _parse("2026. 1. 1. 오후 3:28: 한지우님이 박서연님을 초대했습니다.")


def test_잘못된_날짜는_건너뛴다() -> None:
    text = "\n".join(
        [
            _line("2026. 13. 45.", "오전", "10:00", OWNER, "잘못된 날짜"),
            _line("2026. 1. 1.", "오전", "10:01", OWNER, "정상"),
        ]
    )

    messages = _parse(text).messages

    assert len(messages) == 1
    assert messages[0].content == "정상"


# --- 발신자 ---


def test_발신자명에_공백이_있어도_파싱된다() -> None:
    text = _line("2026. 1. 1.", "오전", "10:00", "홍 길동", "안녕")

    assert _parse(text).messages[0].sender == "홍 길동"


def test_내용에_콜론이_있어도_파싱된다() -> None:
    text = _line("2026. 1. 1.", "오전", "10:00", OWNER, "시간은 10:30 이야")

    assert _parse(text).messages[0].content == "시간은 10:30 이야"


# --- 통계 연동 ---


def test_통계_집계와_연결된다(sample: Conversation) -> None:
    from app.analysis.statistics import collect

    statistics = collect(sample)

    assert 0 <= statistics.reply_speed <= 100
    assert statistics.reply_speed != 50
    assert 0 <= statistics.participation_rate <= 100
