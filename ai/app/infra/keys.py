"""RSA 개인키 로드.

PEM 파일에서 개인키를 읽어 캐시한다. 키 자체는 로그·예외에 남기지 않는다.
"""

import logging
from functools import lru_cache
from pathlib import Path

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.rsa import RSAPrivateKey

from app.core.config import get_settings
from app.core.exceptions import KeyLoadError

logger = logging.getLogger(__name__)


@lru_cache
def get_private_key() -> RSAPrivateKey:
    """RSA 개인키를 반환한다. 최초 호출 시 파일에서 읽는다."""
    path = Path(get_settings().rsa_private_key_path)

    if not path.is_file():
        logger.error("RSA 개인키 파일을 찾을 수 없습니다: %s", path)
        raise KeyLoadError()

    try:
        key = serialization.load_pem_private_key(path.read_bytes(), password=None)
    except Exception as e:
        logger.error("RSA 개인키를 해석하지 못했습니다")
        raise KeyLoadError() from e

    if not isinstance(key, RSAPrivateKey):
        logger.error("RSA 개인키가 아닙니다: %s", type(key).__name__)
        raise KeyLoadError()

    return key
