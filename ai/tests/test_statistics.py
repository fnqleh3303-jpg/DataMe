"""규칙 기반 통계 집계 검증."""

from datetime import UTC, datetime, timedelta

import pytest

from app.analysis.models import Conversation, Message
from app.analysis.parser import ChatParser, FakeChatParser
from app.analysis.statistics import collect

BASE = datetime(2026, 7, 1, 10, 0, tzinfo=UTC)
OWNER = "민서"


def _conversation(
    entries: list[tuple[str, str, int]], owner: str = OWNER
) -> Conversation:
    """(발신자, 내용, 경과 분) 목록으로 대화를 만든다."""
    return Conversation(
        owner_name=owner,
        messages=tuple(
            Message(sender, content, BASE + timedelta(minutes=minutes))
            for sender, content, minutes in entries
        ),
    )


# --- 자료구조 ---


def test_참여자_판정() -> None:
    solo = _conversation([("민서", "a", 0), ("은하", "b", 1)])
    group = _conversation([("민서", "a", 0), ("은하", "b", 1), ("서준", "c", 2)])

    assert solo.participant_count == 2
    assert not solo.is_group
    assert group.participant_count == 3
    assert group.is_group
    assert group.other_names == frozenset({"은하", "서준"})


def test_본인_발화_분리() -> None:
    conversation = _conversation(
        [("민서", "a", 0), ("은하", "b", 1), ("민서", "c", 2)]
    )

    assert len(conversation.own_messages) == 2
    assert len(conversation.other_messages) == 1


def test_fake_파서() -> None:
    parser = FakeChatParser((Message(OWNER, "안녕", BASE),))

    conversation = parser.parse("원문", owner_name=OWNER)

    assert issubclass(FakeChatParser, ChatParser)
    assert conversation.owner_name == OWNER
    assert parser.calls == ["원문"]


# --- 응답 속도 ---


@pytest.mark.parametrize(
    ("delay_minutes", "expected"),
    [
        (0, 95),
        (3, 80),
        (10, 65),
        (30, 45),
        (120, 30),
        (300, 15),
    ],
)
def test_응답_속도_구간(delay_minutes: int, expected: int) -> None:
    conversation = _conversation(
        [("은하", "뭐해", 0), (OWNER, "ㅇㅇ", delay_minutes)]
    )

    assert collect(conversation).reply_speed == expected


def test_수면_구간은_제외된다() -> None:
    """12시간을 넘는 간격은 집계하지 않는다.

    제외되지 않으면 중앙값이 6시간대가 되어 최저 점수가 나온다.
    """
    conversation = _conversation(
        [
            ("은하", "자니", 0),
            (OWNER, "응 잤어", 60 * 13),  # 제외
            ("은하", "뭐해", 60 * 13 + 10),
            (OWNER, "ㅇㅇ", 60 * 13 + 11),  # 1분
        ]
    )

    assert collect(conversation).reply_speed == 80

def test_연속_발화는_첫_건만_센다() -> None:
    """두 번째 발화까지 세면 중앙값이 커져 점수가 낮아진다."""
    conversation = _conversation(
        [
            ("은하", "뭐해", 0),
            (OWNER, "ㅇㅇ", 1),  # 1분
            (OWNER, "왜", 100),  # 응답이 아니므로 무시
        ]
    )

    assert collect(conversation).reply_speed == 80

def test_중앙값을_사용한다() -> None:
    """평균이면 마지막 한 건이 결과를 왜곡한다."""
    conversation = _conversation(
        [
            ("은하", "1", 0),
            (OWNER, "a", 1),
            ("은하", "2", 10),
            (OWNER, "b", 11),
            ("은하", "3", 20),
            (OWNER, "c", 200),
        ]
    )

    assert collect(conversation).reply_speed == 80


# --- 참여 비율 ---


def test_단체_대화는_기대치_대비로_환산한다() -> None:
    """4 명 대화에서 25% 는 평균적인 참여이므로 중간 점수가 나와야 한다."""
    balanced = _conversation(
        [("민서", "a", 0), ("은하", "b", 1), ("서준", "c", 2), ("우정", "d", 3)]
    )
    active = _conversation(
        [
            ("민서", "a", 0),
            ("민서", "b", 1),
            ("민서", "c", 2),
            ("은하", "d", 3),
            ("서준", "e", 4),
            ("우정", "f", 5),
        ]
    )

    assert collect(balanced).participation_rate < collect(active).participation_rate
    assert collect(active).participation_rate == 100


def test_발화가_적으면_낮은_점수() -> None:
    conversation = _conversation(
        [("은하", "a", 0), ("은하", "b", 1), ("은하", "c", 2), (OWNER, "d", 3)]
    )

    assert collect(conversation).participation_rate < 50


# --- 중립값 금지 ---


def test_성향_점수는_50을_반환하지_않는다() -> None:
    """발화 수가 기대치와 정확히 같아도 50 이 나오면 안 된다."""
    conversation = _conversation(
        [("민서", "a", 0), ("은하", "b", 1), ("민서", "c", 2), ("은하", "d", 3)]
    )

    statistics = collect(conversation)

    assert statistics.participation_rate != 50
    assert statistics.reply_speed != 50


def test_빈_대화도_50을_반환하지_않는다() -> None:
    statistics = collect(_conversation([]))

    assert statistics.reply_speed != 50
    assert statistics.participation_rate != 50


# --- 말버릇 ---


def test_상위_표현을_센다() -> None:
    conversation = _conversation(
        [
            (OWNER, "아니 근데 진짜 그래", 0),
            (OWNER, "아니 진짜 대박", 1),
            (OWNER, "근데 아니 진짜 그렇네", 2),
        ]
    )

    words = dict(collect(conversation).word_count)

    assert words["아니"] == 3
    assert words["진짜"] == 3


def test_참여자_이름은_제외한다() -> None:
    conversation = _conversation(
        [
            (OWNER, "은하 은하 은하 뭐해", 0),
            ("은하", "왜", 1),
            (OWNER, "은하 은하 은하 밥먹자", 2),
        ]
    )

    words = dict(collect(conversation).word_count)

    assert "은하" not in words


def test_등장_횟수가_적으면_제외한다() -> None:
    conversation = _conversation([(OWNER, "아니 근데 진짜", 0)])

    assert collect(conversation).word_count == ()


def test_상대_발화는_세지_않는다() -> None:
    conversation = _conversation(
        [
            ("서준", "진짜 진짜 진짜 진짜", 0),
            (OWNER, "그렇구나", 1),
        ]
    )

    assert collect(conversation).word_count == ()


def test_계약_길이_제약() -> None:
    conversation = _conversation(
        [(OWNER, "안녕하세요 반갑습니다 감사합니다", i) for i in range(5)]
    )

    for word, _ in collect(conversation).word_count:
        assert 2 <= len(word) <= 10


# --- 비율 지표 ---


def test_질문_비율() -> None:
    conversation = _conversation(
        [
            (OWNER, "이거 맞아?", 0),
            (OWNER, "어디야", 1),
            (OWNER, "그렇구나", 2),
            (OWNER, "알겠습니다", 3),
        ]
    )

    assert collect(conversation).question_rate == 50


def test_공감_표현_비율() -> None:
    conversation = _conversation(
        [
            (OWNER, "헐 대박", 0),
            (OWNER, "맞아 그러니까", 1),
            (OWNER, "음", 2),
            (OWNER, "그냥 그렇지", 3),
        ]
    )

    assert collect(conversation).empathy_day_avg == 50

def test_웃음_표현_비율() -> None:
    conversation = _conversation(
        [
            (OWNER, "대박 ㅋㅋㅋ", 0),
            (OWNER, "그렇구나 ㅎㅎ", 1),
            (OWNER, "아 진짜 ㅋㅋ", 2),
            (OWNER, "음 ㅎㅎㅎ", 3),
        ]
    )

    statistics = collect(conversation)

    assert statistics.lmao_rate == 50
    assert statistics.lol_rate == 50


def test_비율_지표는_0에서_100_사이() -> None:
    conversation = _conversation([(OWNER, "ㅋㅋ 진짜?", i) for i in range(5)])
    statistics = collect(conversation)

    for value in (
        statistics.question_rate,
        statistics.lmao_rate,
        statistics.lol_rate,
    ):
        assert 0 <= value <= 100


# --- 결정성 ---


def test_같은_입력은_같은_결과() -> None:
    conversation = _conversation(
        [("은하", "뭐해", 0), (OWNER, "아니 근데 진짜 ㅋㅋ", 1)]
    )

    assert collect(conversation) == collect(conversation)