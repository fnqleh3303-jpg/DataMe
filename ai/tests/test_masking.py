"""PII 마스킹 검증."""

import pytest

from app.analysis.masking import mask, mask_all

# --- 전화번호 ---


@pytest.mark.parametrize(
    "text",
    [
        "010-1234-5678",
        "01012345678",
        "010 1234 5678",
        "011-123-4567",
        "02-123-4567",
        "031-1234-5678",
    ],
)
def test_전화번호_마스킹(text: str) -> None:
    masked = mask(f"번호 {text} 로 연락줘")

    assert "[전화번호]" in masked
    assert text not in masked


def test_전화번호_치환_후에도_문장이_유지된다() -> None:
    """완전히 지우면 말투를 읽을 수 없다."""
    assert mask("번호 010-1234-5678 로 연락줘") == "번호 [전화번호] 로 연락줘"


# --- 주민번호·카드번호 ---


@pytest.mark.parametrize("text", ["990101-1234567", "990101 1234567"])
def test_주민번호_마스킹(text: str) -> None:
    masked = mask(f"내 번호는 {text} 야")

    assert "[주민번호]" in masked
    assert text not in masked


@pytest.mark.parametrize(
    "text", ["1234-5678-9012-3456", "1234 5678 9012 3456", "1234567890123456"]
)
def test_카드번호_마스킹(text: str) -> None:
    masked = mask(f"카드 {text} 등록했어")

    assert "[카드번호]" in masked
    assert text not in masked


# --- 계좌번호 ---


@pytest.mark.parametrize(
    "prefix",
    ["국민", "신한", "카카오뱅크", "토스", "계좌", "입금해줘", "송금할게"],
)
def test_문맥이_있으면_계좌번호로_판정(prefix: str) -> None:
    masked = mask(f"{prefix} 1002-123-456789")

    assert "[계좌번호]" in masked


@pytest.mark.parametrize("text", ["2025-06-14", "2024-08-16"])
def test_날짜는_계좌번호가_아니다(text: str) -> None:
    """형태만으로는 구분되지 않아 문맥을 함께 본다."""
    assert mask(f"{text} 에 만나자") == f"{text} 에 만나자"


def test_문맥이_있어도_날짜는_제외한다() -> None:
    masked = mask("입금은 2025-06-14 에 했어")

    assert "[계좌번호]" not in masked


def test_문맥이_없으면_숫자를_건드리지_않는다() -> None:
    assert mask("1002-123-456789") == "1002-123-456789"


def test_계좌번호_안의_전화번호_패턴을_잘라내지_않는다() -> None:
    """1002-123-456789 안에는 02-123-4567 이 들어 있다."""
    masked = mask("국민 1002-123-456789 로 입금해줘")

    assert masked == "국민 [계좌번호] 로 입금해줘"


# --- 이메일·URL ---


@pytest.mark.parametrize(
    "text", ["hong@example.com", "hong.gil-dong+tag@sub.example.co.kr"]
)
def test_이메일_마스킹(text: str) -> None:
    masked = mask(f"{text} 로 보내줘")

    assert "[이메일]" in masked
    assert text not in masked


@pytest.mark.parametrize(
    "text",
    [
        "https://www.youtube.com/shorts/abc123?feature=share",
        "http://example.com",
        "https://naver.me/GL8IB8mB",
        "www.example.com",
    ],
)
def test_url_마스킹(text: str) -> None:
    """링크는 식별 토큰을 품을 수 있고 말투 분석에도 노이즈다."""
    masked = mask(f"이거 {text} 봤어?")

    assert "[링크]" in masked
    assert text not in masked


def test_url_안의_이메일은_중복_처리되지_않는다() -> None:
    masked = mask("https://example.com/user@test.com 확인")

    assert masked == "[링크] 확인"


# --- 과잉 마스킹 방지 ---


@pytest.mark.parametrize(
    "text",
    [
        "오후 3시 30분에 보자",
        "가격이 15000원이야",
        "12600원씩 나눠서",
        "3-4명 정도 올 것 같아",
        "2024년 8월 16일",
        "ㅋㅋㅋ 진짜 대박이다",
        "내일 10시에 만나",
    ],
)
def test_일반_텍스트는_그대로_유지된다(text: str) -> None:
    assert mask(text) == text


def test_말투_표현은_보존된다() -> None:
    text = "아니 근데 진짜 ㅋㅋㅋ 대박 아니야?"

    assert mask(text) == text


# --- 복합 ---


def test_여러_항목이_함께_있어도_처리된다() -> None:
    text = (
        "내 번호 010-1234-5678 이고 메일은 hong@example.com 이야 "
        "https://example.com 도 참고해"
    )

    masked = mask(text)

    assert "[전화번호]" in masked
    assert "[이메일]" in masked
    assert "[링크]" in masked
    assert "010" not in masked
    assert "hong@" not in masked


def test_여러_줄_텍스트() -> None:
    text = "첫째 줄 010-1234-5678\n둘째 줄 hong@example.com"

    masked = mask(text)

    assert masked.count("\n") == 1
    assert "[전화번호]" in masked
    assert "[이메일]" in masked


def test_빈_문자열() -> None:
    assert mask("") == ""


def test_여러_텍스트_일괄_처리() -> None:
    results = mask_all(["010-1234-5678", "일반 텍스트", "hong@example.com"])

    assert results == ["[전화번호]", "일반 텍스트", "[이메일]"]


# --- 벡터 저장 연동 ---


def test_벡터_저장_텍스트에_pii_가_남지_않는다() -> None:
    from datetime import UTC, datetime

    from app.analysis.models import Conversation, Message
    from app.analysis.vector_store import build_style_chunks

    conversation = Conversation(
        owner_name="민서",
        messages=(
            Message("민서", "내 번호 010-1234-5678 로 연락줘", datetime.now(UTC)),
            Message("민서", "메일은 hong@example.com 이야", datetime.now(UTC)),
        ),
    )

    texts = [chunk.text for chunk in build_style_chunks(conversation)]

    assert all("010-1234-5678" not in text for text in texts)
    assert all("hong@example.com" not in text for text in texts)
    assert any("[전화번호]" in text for text in texts)
