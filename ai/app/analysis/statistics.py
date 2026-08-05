"""규칙 기반 통계 집계.

시간·빈도처럼 정확한 계산이 필요한 지표를 산출한다. LLM 은 토큰 단위 계수와
시각 연산을 신뢰성 있게 수행하지 못하므로 이 지표들은 여기서 확정하고,
의미 해석이 필요한 지표는 이 값들을 입력으로 받아 LLM 이 판단한다.

성향 점수는 중립값 50 을 반환하지 않는다. 계약에서 금지하고 있으며,
어느 쪽으로든 기울어야 프로필 표현이 성립하기 때문이다.
"""

import re
from collections import Counter
from dataclasses import dataclass
from datetime import timedelta
from statistics import median
from typing import Final

from kiwipiepy import Kiwi

from app.analysis.models import Conversation, Message
from app.core.config import get_settings

# 응답 간격이 이보다 크면 수면·장기 이탈로 보고 집계에서 제외한다
_MAX_REPLY_GAP: Final = timedelta(hours=12)

# 응답 시간 중앙값 → 점수. 경계값이 50 을 만들지 않도록 배치했다
_REPLY_SPEED_TABLE: Final[tuple[tuple[timedelta, int], ...]] = (
    (timedelta(minutes=1), 95),
    (timedelta(minutes=5), 80),
    (timedelta(minutes=15), 65),
    (timedelta(hours=1), 45),
    (timedelta(hours=3), 30),
)
_REPLY_SPEED_SLOWEST: Final = 15

# 대화 기록이 없어 판단할 수 없을 때 쓰는 값. 중립값 50 은 사용할 수 없다
_UNKNOWN_SCORE: Final = 49

# wordCount 산출 기준
_WORD_MAX_LENGTH: Final = 10  # 계약 제약과 동일

# 명사·부사·형용사 어간과 채팅 특유의 기호성 표현을 대상으로 한다
_WORD_TAGS: Final[frozenset[str]] = frozenset(
    {"NNG", "NNP", "MAG", "MAJ", "VA", "IC", "SW"}
)
_STOPWORDS: Final[frozenset[str]] = frozenset(
    {"것", "거", "수", "때", "좀", "그", "저", "이", "나", "너", "우리"}
)

# 의문형 판정. 종결어미만으로는 평서·의문 구분이 어렵다
# (같은 "먹어"가 질문도 서술도 됨). 물음표와 의문사를 주 신호로 삼고,
# 종결어미는 오탐이 적은 것만 남긴다
_QUESTION_PATTERN: Final = re.compile(
    r"[?？]"
    r"|(?:뭐|무슨|무엇|어디|언제|누구|누가|왜|어떻게|어떤|몇)"
    r"|(?:나요|까요|는지|을까|ㄹ까)(?=[\sㅋㅎ~.!]*$)"
)

# 공감 표현. 감탄·동조·위로 세 갈래로 둔다
_EMPATHY_PATTERN: Final = re.compile(
    r"헐|대박|우와|와우|아이고|어떡해|미쳤|쩐다|ㄷㄷ|"
    r"맞아|그러니까|그치|인정|그러게|ㅇㅈ|그러네|"
    r"힘내|고생|괜찮|수고|축하|화이팅|파이팅"
)

# ㅋ 와 ㅎ 는 뉘앙스가 달라 따로 센다
_LMAO_PATTERN: Final = re.compile(r"ㅋ{2,}")
_LOL_PATTERN: Final = re.compile(r"ㅎ{2,}")


@dataclass(frozen=True)
class ChatStatistics:
    """규칙 기반으로 산출한 지표.

    성향 점수(reply_speed, participation_rate)는 계약 제약에 따라 중립값
    50 을 갖지 않는다. 나머지는 비율·횟수이므로 제약이 없다.
    """

    reply_speed: int
    participation_rate: int
    question_rate: int
    empathy_day_avg: int
    lmao_rate: int
    lol_rate: int
    word_count: tuple[tuple[str, int], ...]


def _clamp(value: float) -> int:
    """0~100 으로 자르고 중립값 50 을 피한다."""
    score = round(max(0.0, min(100.0, value)))
    return 49 if score == 50 else score


def _reply_gaps(conversation: Conversation) -> list[timedelta]:
    """타인 발화 직후 본인이 응답하기까지의 간격.

    본인이 연속으로 보낸 메시지는 첫 건만 센다. 단체 대화에서는 그 발화가
    본인을 향한 것인지 알 수 없으므로, 특정인에 대한 응답이 아니라 대화
    흐름에 얼마나 빨리 반응하는지로 해석한다.
    """
    gaps: list[timedelta] = []
    pending: Message | None = None

    for message in conversation.messages:
        if message.sender != conversation.owner_name:
            pending = message
            continue

        if pending is None:
            continue

        gap = message.sent_at - pending.sent_at
        pending = None

        if timedelta(0) <= gap <= _MAX_REPLY_GAP:
            gaps.append(gap)

    return gaps


def reply_speed(conversation: Conversation) -> int:
    """응답 시간 중앙값을 점수로 환산한다.

    평균 대신 중앙값을 쓴다. 자다 깨서 답한 한 건이 전체를 왜곡하기 때문이다.
    BE 는 50 초과를 토끼형, 미만을 거북이형으로 해석한다. 구간표는 빠를수록
    높은 점수여야 한다.
    """
    gaps = _reply_gaps(conversation)

    if not gaps:
        return _UNKNOWN_SCORE

    center = median(gaps)

    for threshold, score in _REPLY_SPEED_TABLE:
        if center < threshold:
            return score

    return _REPLY_SPEED_SLOWEST


def participation_rate(conversation: Conversation) -> int:
    """참여자 수 대비 발화 비율을 점수로 환산한다.

    5 명이 참여하는 대화에서 20% 는 평균적인 참여이므로, 단순 비율이 아니라
    기대치(100 / 참여자 수) 대비로 환산한다. 기대치와 같으면 50 이 되는데
    중립값을 쓸 수 없으므로 발화 길이 비율로 한 번 더 판정한다.

    BE 는 50 초과를 진행자형, 미만을 청중형으로 해석한다.
    """
    total = len(conversation.messages)

    if total == 0:
        return _UNKNOWN_SCORE

    expected = 1 / conversation.participant_count
    actual = len(conversation.own_messages) / total

    # 기대치를 50 점에 맞추고 그 두 배를 100 점으로 본다
    score = actual / (expected * 2) * 100

    if round(max(0.0, min(100.0, score))) == 50:
        return _participation_by_length(conversation, expected)

    return _clamp(score)


def _participation_by_length(conversation: Conversation, expected: float) -> int:
    """발화 수가 기대치와 같을 때 글자 수로 재판정한다."""
    own_length = sum(len(m.content) for m in conversation.own_messages)
    total_length = sum(len(m.content) for m in conversation.messages)

    if total_length == 0:
        return _UNKNOWN_SCORE

    score = (own_length / total_length) / (expected * 2) * 100
    return _clamp(score)


_kiwi: Kiwi | None = None


def _tokenizer() -> Kiwi:
    """형태소 분석기 싱글턴. 초기화 비용이 크므로 재사용한다."""
    global _kiwi
    if _kiwi is None:
        _kiwi = Kiwi()
    return _kiwi


def _name_variants(name: str) -> set[str]:
    """호칭으로 쓰이는 이름 변형.

    한국 이름은 성을 떼고 부르는 경우가 많아 발신자명 그대로만 제외하면
    "이요한" 은 걸러지고 "요한" 은 남는다.
    """
    variants = {name}

    if len(name) >= 3:
        variants.add(name[1:])  # 성 제외
    if len(name) >= 2:
        variants.add(name[-2:])  # 끝 두 글자

    return variants


# ㅋㅋㅋ 와 ㅋㅋㅋㅋㅋ 는 같은 표현이므로 하나로 모은다
_REPEAT_PATTERN: Final = re.compile(r"([ㄱ-ㅎㅏ-ㅣ])\1{1,}")


def _normalize_repeats(form: str) -> str:
    """반복되는 자모를 두 글자로 줄인다."""
    return _REPEAT_PATTERN.sub(r"\1\1", form)


def _excluded_words(conversation: Conversation) -> set[str]:
    excluded = set(_STOPWORDS)

    for sender in conversation.senders:
        excluded |= {variant.lower() for variant in _name_variants(sender)}

    return excluded


def word_count(conversation: Conversation) -> tuple[tuple[str, int], ...]:
    """본인 발화에서 자주 쓴 표현 상위 N 개를 센다.

    참여자 이름은 호칭으로 반복되므로 말버릇으로 보기 어려워 제외한다.
    """
    excluded = _excluded_words(conversation)
    counter: Counter[str] = Counter()

    for message in conversation.own_messages:
        for token in _tokenizer().tokenize(message.content):
            if token.tag not in _WORD_TAGS:
                continue

            form = token.form.strip()

            if len(form) < 2 or len(form) > _WORD_MAX_LENGTH:
                continue
            if form.lower() in excluded:
                continue

            form = _normalize_repeats(form)
            counter[form] += 1

    settings = get_settings()

    return tuple(
        (word, count)
        for word, count in counter.most_common(settings.word_top_n)
        if count >= settings.word_min_count
    )



def _rate(matched: int, total: int) -> int:
    """비율을 0~100 정수로 환산한다. 중립값 제약은 적용하지 않는다."""
    if total == 0:
        return 0
    return round(matched / total * 100)


def question_rate(conversation: Conversation) -> int:
    """본인 발화 중 질문의 비율."""
    own = conversation.own_messages
    matched = sum(1 for m in own if _QUESTION_PATTERN.search(m.content))
    return _rate(matched, len(own))


def empathy_day_avg(conversation: Conversation) -> int:
    """본인 발화 중 공감 표현이 든 비율.

    일평균 횟수는 대화 기간이 길수록 0 에 수렴해 지표로 쓸 수 없었다.
    필드명은 계약 호환을 위해 유지한다.
    """
    own = conversation.own_messages
    matched = sum(1 for m in own if _EMPATHY_PATTERN.search(m.content))
    return _rate(matched, len(own))


def lmao_rate(conversation: Conversation) -> int:
    """본인 발화 중 ㅋ 표현의 비율."""
    own = conversation.own_messages
    matched = sum(1 for m in own if _LMAO_PATTERN.search(m.content))
    return _rate(matched, len(own))


def lol_rate(conversation: Conversation) -> int:
    """본인 발화 중 ㅎ 표현의 비율."""
    own = conversation.own_messages
    matched = sum(1 for m in own if _LOL_PATTERN.search(m.content))
    return _rate(matched, len(own))


def collect(conversation: Conversation) -> ChatStatistics:
    """규칙 기반 지표를 한 번에 산출한다.

    S15P11B204-151 의 LLM 분석은 이 결과를 프롬프트 입력으로 받아
    의미 해석이 필요한 지표를 판단한다.
    """
    return ChatStatistics(
        reply_speed=reply_speed(conversation),
        participation_rate=participation_rate(conversation),
        question_rate=question_rate(conversation),
        empathy_day_avg=empathy_day_avg(conversation),
        lmao_rate=lmao_rate(conversation),
        lol_rate=lol_rate(conversation),
        word_count=word_count(conversation),
    )
