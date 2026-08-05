"""로깅 설정과 민감 데이터 차단.

원칙은 "애초에 넣지 않는 것"이다. prompt·채팅 원문·키는 로그 호출 인자로
전달하지 않는다. 아래 필터는 실수로 섞여 들어간 경우를 막는 마지막 방어선이며,
이것에 의존해 원문을 로그에 넘기면 안 된다.
"""

import logging
import re
from typing import Final

from app.core.config import get_settings

_REDACTED: Final = "[REDACTED]"
_MAX_MESSAGE_LENGTH: Final = 500

_PATTERNS: Final[tuple[tuple[re.Pattern[str], str], ...]] = (
    # OpenAI 계열 API 키
    (re.compile(r"sk-[A-Za-z0-9_\-]{12,}"), _REDACTED),
    # key: value 형태의 자격 증명. 값이 여러 토큰일 수 있어 줄 끝까지 가린다
    (
        re.compile(
            r"(?i)\b(authorization|api[_-]?key|access[_-]?token|secret)\b\s*[:=]\s*.+"
        ),
        r"\1=" + _REDACTED,
    ),
    # 헤더 이름 없이 노출된 Bearer 토큰
    (re.compile(r"(?i)\bbearer\s+\S+"), "Bearer " + _REDACTED),
)


class SensitiveDataFilter(logging.Filter):
    """자격 증명을 마스킹하고 과도하게 긴 메시지를 절삭한다."""

    def filter(self, record: logging.LogRecord) -> bool:
        message = record.getMessage()

        for pattern, replacement in _PATTERNS:
            message = pattern.sub(replacement, message)

        if len(message) > _MAX_MESSAGE_LENGTH:
            original_length = len(message)
            message = (
                f"{message[:_MAX_MESSAGE_LENGTH]}"
                f"...[truncated, {original_length} chars]"
            )

        record.msg = message
        record.args = ()
        return True


def configure_logging() -> None:
    """루트 로거를 구성한다. 애플리케이션 기동 시 1회 호출한다."""
    settings = get_settings()

    handler = logging.StreamHandler()
    handler.setFormatter(
        logging.Formatter("%(asctime)s %(levelname)s %(name)s - %(message)s")
    )
    handler.addFilter(SensitiveDataFilter())

    root = logging.getLogger()
    root.handlers.clear()
    root.addHandler(handler)
    root.setLevel(settings.log_level)

    # uvicorn 은 자체 handler 를 쓰므로 루트로 넘겨 동일한 필터를 거치게 한다
    for name in ("uvicorn", "uvicorn.access", "uvicorn.error"):
        uvicorn_logger = logging.getLogger(name)
        uvicorn_logger.handlers.clear()
        uvicorn_logger.propagate = True
