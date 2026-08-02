"""개인정보 마스킹.

LLM 프롬프트와 벡터 저장소로 나가는 모든 텍스트에 적용한다. 완전히 지우지
않고 라벨로 치환하는 이유는 문장 구조를 유지하기 위해서다. "번호 [전화번호]
로 연락줘" 는 말투를 읽을 수 있지만 "번호 로 연락줘" 는 그렇지 않다.

구조가 뚜렷한 항목만 다룬다. 주소나 실명처럼 의미 해석이 필요한 항목은
정규식으로 판별할 수 없어 범위 밖이다.
"""

import re
from typing import Final

# 계좌번호로 볼 수 있는 문맥. 형태만으로는 날짜·전화번호와 구분되지 않는다
_ACCOUNT_CONTEXT: Final = (
    r"계좌|입금|송금|이체|보내|부쳐|쏴|"
    r"국민|신한|우리|하나|농협|기업|산업|수협|새마을|우체국|"
    r"카카오뱅크|케이뱅크|토스|씨티|SC제일|부산|대구|광주|전북|경남"
)

_RULES: Final[tuple[tuple[re.Pattern[str], str], ...]] = (
    # URL 은 개인 식별 토큰을 품을 수 있고 말투 분석에도 노이즈다
    (re.compile(r"https?://\S+|www\.\S+"), "[링크]"),
    # 이메일. URL 보다 뒤에 두어 링크 안의 주소를 중복 처리하지 않는다
    (re.compile(r"[\w.+-]+@[\w-]+\.[\w.-]+"), "[이메일]"),
    # 주민등록번호
    (re.compile(r"\d{6}[-\s]?[1-4]\d{6}"), "[주민번호]"),
    # 카드번호 (4-4-4-4)
    (re.compile(r"\d{4}[-\s]?\d{4}[-\s]?\d{4}[-\s]?\d{4}"), "[카드번호]"),
    # 휴대전화
    (re.compile(r"01[016-9][-.\s]?\d{3,4}[-.\s]?\d{4}"), "[전화번호]"),
    # 일반 전화
    (
        re.compile(r"(?<!\d)0(?:2|[3-6][1-5])[-.\s]?\d{3,4}[-.\s]?\d{4}(?!\d)"),
        "[전화번호]",
    ),
    
)

# 계좌번호는 문맥이 있을 때만 판정한다
_ACCOUNT_PATTERN: Final = re.compile(r"\d{2,6}[-\s]\d{2,6}[-\s]\d{2,7}")
_ACCOUNT_CONTEXT_PATTERN: Final = re.compile(_ACCOUNT_CONTEXT)
_DATE_LIKE_PATTERN: Final = re.compile(r"^(?:19|20)\d{2}[-\s]")


def _mask_accounts(text: str) -> str:
    """문맥이 있을 때만 계좌번호를 가린다.

    은행명이나 송금 관련 표현이 같은 줄에 없으면 날짜일 가능성이 높다.
    2025-06-14 같은 값이 계좌로 오인되는 것을 막는다.
    """
    if not _ACCOUNT_CONTEXT_PATTERN.search(text):
        return text

    def _replace(match: re.Match[str]) -> str:
        if _DATE_LIKE_PATTERN.match(match.group()):
            return match.group()
        return "[계좌번호]"

    return _ACCOUNT_PATTERN.sub(_replace, text)

def mask(text: str) -> str:
    """텍스트에서 개인정보를 라벨로 치환한다.

    계좌번호를 먼저 처리한다. 계좌 형태 안에 전화번호 패턴이 포함될 수 있어
    (1002-123-456789 안의 02-123-4567) 순서가 뒤바뀌면 중간이 잘린다.
    """
    masked = _mask_accounts(text)

    for pattern, label in _RULES:
        masked = pattern.sub(label, masked)

    return masked


def mask_all(texts: list[str]) -> list[str]:
    """여러 텍스트를 한 번에 마스킹한다."""
    return [mask(text) for text in texts]