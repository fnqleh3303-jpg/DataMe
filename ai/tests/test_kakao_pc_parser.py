"""카카오톡 PC 파서 검증."""

from pathlib import Path

import pytest

from app.analysis.kakao_pc_parser import PcKakaoParser
from app.analysis.models import Conversation
from app.analysis.parser import ChatParser
from app.core.exceptions import ChatParseError

SAMPLE_PATH = Path(__file__).resolve().parent / "fixtures" / "kakao-pc-sample.txt"
OWNER = "한지우"
DATE_LINE = "--------------- 2026년 1월 1일 목요일 ---------------"


@pytest.fixture(scope="module")
def sample() -> Conversation:
    raw = SAMPLE_PATH.read_text(encoding="utf-8")
    return PcKakaoParser().parse(raw, owner_name=OWNER)


def _parse(text: str, owner: str = OWNER) -> Conversation:
    return PcKakaoParser().parse(text, owner_name=owner)


def _line(meridiem: str, time: str, sender: str, content: str) -> str:
    return f"[{sender}] [{meridiem} {time}] {content}"


def _dated(*lines: str) -> str:
    """날짜 구분선을 앞에 붙인다. PC 형식은 메시지 줄에 날짜가 없다."""
    return "\n".join([DATE_LINE, *lines])


# --- 인터페이스 ---


def test_인터페이스를_따른다() -> None:
    assert issubclass(PcKakaoParser, ChatParser)


# --- 샘플 전체 ---


def test_샘플_파싱(sample: Conversation) -> None:
    assert len(sample.messages) == 13
    assert sample.senders == frozenset({"한지우", "최민준", "박서연"})
    assert sample.is_group


def test_시각_오름차순(sample: Conversation) -> None:
    times = [m.sent_at for m in sample.messages]

    assert times == sorted(times)


def test_본인_발화_분리(sample: Conversation) -> None:
    assert all(m.sender == OWNER for m in sample.own_messages)
    assert all(m.sender != OWNER for m in sample.other_messages)


# --- 날짜 구분선 상태 추적 ---


def test_구분선을_따라_날짜가_바뀐다() -> None:
    text = "\n".join(
        [
            "--------------- 2026년 1월 1일 목요일 ---------------",
            _line("오전", "10:00", OWNER, "첫날"),
            "--------------- 2026년 1월 2일 금요일 ---------------",
            _line("오전", "10:00", OWNER, "다음날"),
        ]
    )

    assert [m.sent_at.day for m in _parse(text).messages] == [1, 2]


def test_샘플의_날짜_경계(sample: Conversation) -> None:
    days = {(m.sent_at.month, m.sent_at.day) for m in sample.messages}

    assert days == {(12, 31), (1, 1), (1, 2)}


def test_구분선_이전_메시지는_건너뛴다() -> None:
    """메시지 줄에 날짜가 없어 시각을 특정할 수 없다."""
    text = "\n".join(
        [
            _line("오전", "10:00", OWNER, "날짜 없음"),
            DATE_LINE,
            _line("오전", "10:01", OWNER, "정상"),
        ]
    )

    messages = _parse(text).messages

    assert len(messages) == 1
    assert messages[0].content == "정상"


def test_잘못된_구분선_이후는_건너뛴다() -> None:
    text = "\n".join(
        [
            "--------------- 2026년 13월 45일 목요일 ---------------",
            _line("오전", "10:00", OWNER, "잘못된 날짜"),
            DATE_LINE,
            _line("오전", "10:01", OWNER, "정상"),
        ]
    )

    messages = _parse(text).messages

    assert len(messages) == 1
    assert messages[0].content == "정상"


def test_구분선이_연속을_끊는다() -> None:
    """구분선 다음 줄이 어제 마지막 메시지의 이어지는 내용일 수는 없다."""
    text = "\n".join(
        [
            DATE_LINE,
            _line("오후", "11:59", OWNER, "어제 마지막"),
            "--------------- 2026년 1월 2일 금요일 ---------------",
            "붙을 곳 없는 줄",
            _line("오전", "9:00", OWNER, "오늘 첫 메시지"),
        ]
    )

    messages = _parse(text).messages

    assert len(messages) == 2
    assert messages[0].content == "어제 마지막"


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
    text = _dated(_line(meridiem, time, OWNER, "테스트"))

    assert _parse(text).messages[0].sent_at.hour == expected_hour


def test_샘플의_자정과_정오(sample: Conversation) -> None:
    hours = {m.content: m.sent_at.hour for m in sample.messages}

    assert hours["새해 복 많이 받아"] == 0
    assert hours["점심 뭐 먹지"] == 12


@pytest.mark.parametrize("time", ["13:00", "10:99"])
def test_잘못된_시각은_건너뛴다(time: str) -> None:
    text = _dated(
        _line("오후", time, OWNER, "잘못된 시각"),
        _line("오전", "10:00", OWNER, "정상"),
    )

    messages = _parse(text).messages

    assert len(messages) == 1
    assert messages[0].content == "정상"


# --- 시스템 메시지 ---


@pytest.mark.parametrize(
    "system_line",
    [
        "한지우님이 박서연님을 초대했습니다.",
        "박서연님이 들어왔습니다.",
        "박서연님이 나갔습니다.",
        "한지우님이 박서연님을 내보냈습니다.",
    ],
)
def test_시스템_메시지_제외(system_line: str) -> None:
    """대괄호가 없어 여러 줄 메시지의 두 번째 줄과 형태가 같다."""
    text = _dated(_line("오전", "10:00", OWNER, "안녕"), system_line)

    conversation = _parse(text)

    assert len(conversation.messages) == 1
    assert conversation.messages[0].content == "안녕"
    assert conversation.senders == frozenset({OWNER})


def test_헤더와_제목_제외() -> None:
    text = "\n".join(
        [
            "한지우 님과 카카오톡 대화",
            "저장한 날짜 : 2026-01-15 09:30:00",
            "",
            DATE_LINE,
            _line("오전", "10:00", OWNER, "안녕"),
        ]
    )

    assert len(_parse(text).messages) == 1


# --- 여러 줄 메시지 ---


def test_여러_줄_메시지_연결() -> None:
    text = _dated(
        _line("오전", "10:00", OWNER, "첫째 줄"),
        "둘째 줄",
        "셋째 줄",
        _line("오전", "10:05", OWNER, "다음 메시지"),
    )

    messages = _parse(text).messages

    assert len(messages) == 2
    assert messages[0].content == "첫째 줄\n둘째 줄\n셋째 줄"
    assert messages[1].content == "다음 메시지"


def test_마지막_메시지도_연결된다() -> None:
    text = _dated(_line("오전", "10:00", OWNER, "첫째 줄"), "둘째 줄")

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
    text = _dated(
        _line("오전", "10:00", OWNER, content),
        _line("오전", "10:01", OWNER, "실제 발화"),
    )

    messages = _parse(text).messages

    assert len(messages) == 1
    assert messages[0].content == "실제 발화"


def test_미디어_다음_줄은_버린다() -> None:
    """미디어는 메시지로 남지 않으므로 이어붙일 대상도 없다."""
    text = _dated(
        _line("오전", "10:00", OWNER, "실제 발화"),
        _line("오전", "10:01", OWNER, "사진"),
        "붙을 곳 없는 줄",
    )

    messages = _parse(text).messages

    assert len(messages) == 1
    assert messages[0].content == "실제 발화"


def test_문장_속_미디어_단어는_남긴다() -> None:
    text = _dated(_line("오전", "10:00", OWNER, "사진 봤어?"))

    assert _parse(text).messages[0].content == "사진 봤어?"


# --- 발신자와 내용 ---


def test_발신자명에_공백이_있어도_파싱된다() -> None:
    text = _dated(_line("오전", "10:00", "서준이형 싸피", "안녕"))

    assert _parse(text).messages[0].sender == "서준이형 싸피"


def test_내용에_대괄호가_있어도_파싱된다() -> None:
    text = _dated(_line("오전", "10:00", OWNER, "[공지] 회의 있음"))

    assert _parse(text).messages[0].content == "[공지] 회의 있음"


def test_내용에_시각_표기가_있어도_파싱된다() -> None:
    text = _dated(_line("오전", "10:00", OWNER, "[오후 3:00] 에 만나"))

    assert _parse(text).messages[0].content == "[오후 3:00] 에 만나"


# --- 실패 처리 ---


def test_빈_입력은_실패() -> None:
    with pytest.raises(ChatParseError):
        _parse("")


def test_모바일_형식은_실패() -> None:
    with pytest.raises(ChatParseError):
        _parse("2026. 1. 1. 오전 10:00, 한지우 : 안녕")


def test_시스템_메시지만_있으면_실패() -> None:
    with pytest.raises(ChatParseError):
        _parse(_dated("한지우님이 박서연님을 초대했습니다."))


# --- 통계 연동 ---


def test_통계_집계와_연결된다(sample: Conversation) -> None:
    from app.analysis.statistics import collect

    statistics = collect(sample)

    assert 0 <= statistics.reply_speed <= 100
    assert 0 <= statistics.participation_rate <= 100
