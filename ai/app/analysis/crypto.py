"""하이브리드 암호화 복호화.

클라이언트가 AES-256-GCM 으로 채팅을 암호화하고 그 AES 키를 RSA-OAEP 로
감싸 전달한다. AI 는 개인키로 AES 키를 풀고 본문을 복호화한다.

AAD 는 jobId 로 유도하며 전송하지도 저장하지도 않는다. 양쪽이 독립적으로
같은 값을 만들어야 복호화가 성립하므로, 다른 작업의 암호문을 끼워넣는
공격이 차단된다.

평문은 반환값으로만 오간다. 로그·예외에 담지 않는다.
"""

import logging

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

from app.core.exceptions import DecryptionError
from app.infra.keys import get_private_key

logger = logging.getLogger(__name__)

_OAEP = padding.OAEP(
    mgf=padding.MGF1(algorithm=hashes.SHA256()),
    algorithm=hashes.SHA256(),
    label=None,
)


def build_aad(job_id: int) -> bytes:
    """AAD 를 유도한다. 클라이언트와 동일한 규칙이어야 한다."""
    return str(job_id).encode("utf-8")


def unwrap_aes_key(wrapped_key: bytes) -> bytes:
    """RSA 개인키로 AES 키를 복호화한다."""
    try:
        return get_private_key().decrypt(wrapped_key, _OAEP)
    except Exception as e:
        logger.warning("AES 키 복호화에 실패했습니다")
        raise DecryptionError() from e


def decrypt_chat(
    ciphertext: bytes, *, aes_key: bytes, iv: bytes, job_id: int
) -> str:
    """AES-GCM 으로 본문을 복호화한다.

    ciphertext 는 암호문 뒤에 16 바이트 인증 태그가 붙은 형태다. 태그 검증에
    실패하면 데이터가 변조됐거나 키·IV·AAD 가 어긋난 것이다.
    """
    try:
        plain = AESGCM(aes_key).decrypt(iv, ciphertext, build_aad(job_id))
    except InvalidTag as e:
        logger.warning("본문 복호화에 실패했습니다: 인증 태그 불일치")
        raise DecryptionError() from e
    except Exception as e:
        logger.warning("본문 복호화에 실패했습니다")
        raise DecryptionError() from e

    try:
        return plain.decode("utf-8")
    except UnicodeDecodeError as e:
        logger.warning("복호화 결과가 UTF-8 이 아닙니다")
        raise DecryptionError() from e


def encrypt_for_test(
    plain_text: str, *, job_id: int, aes_key: bytes, iv: bytes
) -> bytes:
    """테스트용 암호화.

    클라이언트 구현 전까지 복호화를 검증할 데이터를 만들 수단이 없으므로
    둔다. 이 함수의 파라미터 조합이 곧 클라이언트가 따라야 할 규격이다.
    """
    return AESGCM(aes_key).encrypt(
        iv, plain_text.encode("utf-8"), build_aad(job_id)
    )


def wrap_aes_key_for_test(aes_key: bytes) -> bytes:
    """테스트용 AES 키 래핑. 공개키로 감싼다."""
    return get_private_key().public_key().encrypt(aes_key, _OAEP)