"""하이브리드 암호화 복호화 검증."""

import os

import pytest
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa

from app.analysis.crypto import (
    build_aad,
    decrypt_chat,
    encrypt_for_test,
    unwrap_aes_key,
    wrap_aes_key_for_test,
)
from app.core.exceptions import DecryptionError

JOB_ID = 1024
PLAIN = "아니 근데 진짜 대박이다 ㅋㅋ 오늘 저녁에 뭐 먹을지 고민이야"


@pytest.fixture
def aes_key() -> bytes:
    return os.urandom(32)


@pytest.fixture
def iv() -> bytes:
    return os.urandom(12)


# --- AAD ---


def test_aad_는_job_id_문자열() -> None:
    assert build_aad(1024) == b"1024"


def test_aad_는_job_id_마다_다르다() -> None:
    assert build_aad(1024) != build_aad(1025)


# --- 왕복 ---


def test_암호화_복호화_왕복(aes_key: bytes, iv: bytes) -> None:
    cipher = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=iv)

    assert decrypt_chat(cipher, aes_key=aes_key, iv=iv, job_id=JOB_ID) == PLAIN


def test_인증_태그가_뒤에_붙는다(aes_key: bytes, iv: bytes) -> None:
    """GCM 태그 16 바이트가 암호문 뒤에 연결된다."""
    cipher = encrypt_for_test("가나다", job_id=JOB_ID, aes_key=aes_key, iv=iv)

    assert len(cipher) == len("가나다".encode()) + 16


def test_같은_평문도_iv_가_다르면_암호문이_다르다(aes_key: bytes) -> None:
    first = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=os.urandom(12))
    second = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=os.urandom(12))

    assert first != second


def test_긴_본문도_처리한다(aes_key: bytes, iv: bytes) -> None:
    long_text = PLAIN * 5000

    cipher = encrypt_for_test(long_text, job_id=JOB_ID, aes_key=aes_key, iv=iv)

    assert decrypt_chat(cipher, aes_key=aes_key, iv=iv, job_id=JOB_ID) == long_text


# --- AES 키 래핑 ---


def test_aes_키_래핑_왕복(aes_key: bytes) -> None:
    wrapped = wrap_aes_key_for_test(aes_key)

    assert unwrap_aes_key(wrapped) == aes_key


def test_래핑된_키는_384바이트(aes_key: bytes) -> None:
    """3072 비트 RSA 이므로 aes_key VARBINARY(512) 에 들어간다."""
    assert len(wrap_aes_key_for_test(aes_key)) == 384


def test_잘못된_길이의_래핑키_거부() -> None:
    with pytest.raises(DecryptionError):
        unwrap_aes_key(b"short")


def test_다른_키로_래핑된_값_거부(aes_key: bytes) -> None:
    other_key = rsa.generate_private_key(public_exponent=65537, key_size=3072)
    wrapped = other_key.public_key().encrypt(
        aes_key,
        padding.OAEP(
            mgf=padding.MGF1(algorithm=hashes.SHA256()),
            algorithm=hashes.SHA256(),
            label=None,
        ),
    )

    with pytest.raises(DecryptionError):
        unwrap_aes_key(wrapped)


def test_pkcs1v15_로_래핑된_값_거부(aes_key: bytes) -> None:
    """패딩 방식이 다르면 복호화되지 않는다. FE 와 규격을 맞춰야 하는 이유다."""
    from app.infra.keys import get_private_key

    wrapped = get_private_key().public_key().encrypt(aes_key, padding.PKCS1v15())

    with pytest.raises(DecryptionError):
        unwrap_aes_key(wrapped)


# --- 변조·불일치 거부 ---


def test_변조된_암호문_거부(aes_key: bytes, iv: bytes) -> None:
    cipher = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=iv)
    tampered = cipher[:-1] + bytes([cipher[-1] ^ 0xFF])

    with pytest.raises(DecryptionError):
        decrypt_chat(tampered, aes_key=aes_key, iv=iv, job_id=JOB_ID)


def test_다른_job_id_로는_복호화되지_않는다(aes_key: bytes, iv: bytes) -> None:
    """다른 작업의 암호문을 끼워넣는 공격을 막는다."""
    cipher = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=iv)

    with pytest.raises(DecryptionError):
        decrypt_chat(cipher, aes_key=aes_key, iv=iv, job_id=9999)


def test_잘못된_키_거부(aes_key: bytes, iv: bytes) -> None:
    cipher = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=iv)

    with pytest.raises(DecryptionError):
        decrypt_chat(cipher, aes_key=os.urandom(32), iv=iv, job_id=JOB_ID)


def test_잘못된_iv_거부(aes_key: bytes, iv: bytes) -> None:
    cipher = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=iv)

    with pytest.raises(DecryptionError):
        decrypt_chat(cipher, aes_key=aes_key, iv=os.urandom(12), job_id=JOB_ID)


def test_utf8_이_아닌_결과_거부(aes_key: bytes, iv: bytes) -> None:
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM

    cipher = AESGCM(aes_key).encrypt(iv, b"\xff\xfe\xfd", build_aad(JOB_ID))

    with pytest.raises(DecryptionError):
        decrypt_chat(cipher, aes_key=aes_key, iv=iv, job_id=JOB_ID)


# --- 정보 노출 ---


def test_예외에_평문이_남지_않는다(aes_key: bytes, iv: bytes) -> None:
    secret = "비밀번호는 1234 입니다"
    cipher = encrypt_for_test(secret, job_id=JOB_ID, aes_key=aes_key, iv=iv)

    with pytest.raises(DecryptionError) as exc_info:
        decrypt_chat(cipher, aes_key=aes_key, iv=iv, job_id=9999)

    assert secret not in str(exc_info.value)


def test_예외에_키가_남지_않는다() -> None:
    wrapped = b"A" * 384

    with pytest.raises(DecryptionError) as exc_info:
        unwrap_aes_key(wrapped)

    assert "AAAA" not in str(exc_info.value)


def test_실패_원인이_구분되지_않는다(aes_key: bytes, iv: bytes) -> None:
    """키·IV·AAD 중 무엇이 틀렸는지 알려주면 공격자에게 힌트가 된다."""
    cipher = encrypt_for_test(PLAIN, job_id=JOB_ID, aes_key=aes_key, iv=iv)

    messages = []
    for kwargs in (
        {"aes_key": os.urandom(32), "iv": iv, "job_id": JOB_ID},
        {"aes_key": aes_key, "iv": os.urandom(12), "job_id": JOB_ID},
        {"aes_key": aes_key, "iv": iv, "job_id": 9999},
    ):
        with pytest.raises(DecryptionError) as exc_info:
            decrypt_chat(cipher, **kwargs)
        messages.append(str(exc_info.value))

    assert len(set(messages)) == 1


# --- 공개키 규격 ---


def test_공개키는_spki_pem_으로_추출된다() -> None:
    """BE 가 FE 에 내려주는 형식이며 WebCrypto importKey 가 요구한다."""
    from app.infra.keys import get_private_key

    pem = (
        get_private_key()
        .public_key()
        .public_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PublicFormat.SubjectPublicKeyInfo,
        )
    )

    assert pem.startswith(b"-----BEGIN PUBLIC KEY-----")
