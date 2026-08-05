"""인프라 클라이언트 검증. 실제 외부 의존 없이 동작한다."""

from pathlib import Path
from typing import Any

import pytest
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from pydantic import ValidationError
from qdrant_client import models

from app.core.config import Settings
from app.core.exceptions import InfraError, KeyLoadError, VectorStoreError
from app.infra import keys, qdrant_client, redis_client
from app.infra.qdrant_client import (
    FIELD_RELATION_ID,
    FIELD_USER_ID,
    ensure_collection,
    owner_filter,
)
from app.infra.redis_client import QUEUE_PENDING, QUEUE_PROCESSING


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"


@pytest.fixture(autouse=True)
def _clear_caches() -> None:
    """싱글턴 캐시가 테스트 간에 새지 않도록 초기화한다."""
    keys.get_private_key.cache_clear()
    qdrant_client.get_qdrant.cache_clear()
    redis_client.get_redis.cache_clear()


def _patch_settings(
    monkeypatch: pytest.MonkeyPatch, module: str, **kwargs: Any
) -> None:
    settings = Settings(_env_file=None, **kwargs)
    monkeypatch.setattr(f"{module}.get_settings", lambda: settings)


# --- 설정 ---


def test_기본값() -> None:
    settings = Settings(_env_file=None)

    assert settings.redis_host == "localhost"
    assert settings.redis_port == 6379
    assert settings.mysql_port == 3306
    assert settings.qdrant_collection == "chat_chunks"
    assert settings.embedding_model == "text-embedding-3-small"
    assert settings.embedding_dimension == 1536


@pytest.mark.parametrize(
    ("key", "value"),
    [
        ("REDIS_PORT", "0"),
        ("REDIS_PORT", "70000"),
        ("REDIS_DB", "-1"),
        ("MYSQL_PORT", "0"),
        ("EMBEDDING_DIMENSION", "0"),
    ],
)
def test_잘못된_설정값_거부(
    monkeypatch: pytest.MonkeyPatch, key: str, value: str
) -> None:
    monkeypatch.setenv(key, value)

    with pytest.raises(ValidationError):
        Settings(_env_file=None)


def test_비밀번호는_문자열_변환시_가려진다() -> None:
    settings = Settings(
        _env_file=None,
        redis_password="redis-secret-0000",
        mysql_password="mysql-secret-0000",
        qdrant_api_key="qdrant-secret-0000",
    )

    text = str(settings)

    assert "secret" not in text


# --- RSA 키 ---


def _write_key(path: Path, *, encrypted: bool = False) -> None:
    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    encryption = (
        serialization.BestAvailableEncryption(b"pw")
        if encrypted
        else serialization.NoEncryption()
    )
    path.write_bytes(
        key.private_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PrivateFormat.PKCS8,
            encryption_algorithm=encryption,
        )
    )


def test_개인키_로드(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    path = tmp_path / "private.pem"
    _write_key(path)
    _patch_settings(monkeypatch, "app.infra.keys", rsa_private_key_path=str(path))

    assert keys.get_private_key().key_size == 2048


def test_개인키_캐시(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    path = tmp_path / "private.pem"
    _write_key(path)
    _patch_settings(monkeypatch, "app.infra.keys", rsa_private_key_path=str(path))

    assert keys.get_private_key() is keys.get_private_key()


def test_파일_부재시_오류(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    _patch_settings(
        monkeypatch, "app.infra.keys", rsa_private_key_path=str(tmp_path / "없음.pem")
    )

    with pytest.raises(KeyLoadError):
        keys.get_private_key()


def test_잘못된_형식_거부(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    path = tmp_path / "broken.pem"
    path.write_text("이건 PEM 이 아닙니다", encoding="utf-8")
    _patch_settings(monkeypatch, "app.infra.keys", rsa_private_key_path=str(path))

    with pytest.raises(KeyLoadError):
        keys.get_private_key()


def test_암호화된_키는_거부(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    """현재 구현은 password 없는 키만 지원한다."""
    path = tmp_path / "encrypted.pem"
    _write_key(path, encrypted=True)
    _patch_settings(monkeypatch, "app.infra.keys", rsa_private_key_path=str(path))

    with pytest.raises(KeyLoadError):
        keys.get_private_key()


def test_오류에_경로_외_정보가_없다(
    monkeypatch: pytest.MonkeyPatch, tmp_path: Path
) -> None:
    path = tmp_path / "broken.pem"
    path.write_text("SECRET-KEY-MATERIAL-0000", encoding="utf-8")
    _patch_settings(monkeypatch, "app.infra.keys", rsa_private_key_path=str(path))

    with pytest.raises(KeyLoadError) as exc_info:
        keys.get_private_key()

    assert "SECRET-KEY-MATERIAL" not in str(exc_info.value)


# --- Redis ---


def test_큐_이름() -> None:
    assert QUEUE_PENDING == "queue:analysis:pending"
    assert QUEUE_PROCESSING == "queue:analysis:processing"


def test_redis_클라이언트_싱글턴(monkeypatch: pytest.MonkeyPatch) -> None:
    _patch_settings(monkeypatch, "app.infra.redis_client")

    assert redis_client.get_redis() is redis_client.get_redis()


@pytest.mark.anyio
async def test_redis_연결_실패는_infra_error(monkeypatch: pytest.MonkeyPatch) -> None:
    _patch_settings(
        monkeypatch,
        "app.infra.redis_client",
        redis_port=1,
        request_timeout_seconds=0.5,
    )

    with pytest.raises(InfraError):
        await redis_client.ping()


# --- Qdrant ---


def test_필터에_user_id_가_항상_포함된다() -> None:
    conditions = owner_filter(user_id=77).must

    assert len(conditions) == 1
    assert conditions[0].key == FIELD_USER_ID
    assert conditions[0].match == models.MatchValue(value=77)


def test_필터에_relation_id_추가() -> None:
    conditions = owner_filter(user_id=77, relation_id=3).must

    assert [c.key for c in conditions] == [FIELD_USER_ID, FIELD_RELATION_ID]


def test_user_id_없이는_필터를_만들_수_없다() -> None:
    with pytest.raises(TypeError):
        owner_filter()  # type: ignore[call-arg]


@pytest.mark.anyio
async def test_qdrant_연결_실패는_vector_store_error(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    _patch_settings(
        monkeypatch, "app.infra.qdrant_client", qdrant_url="http://localhost:1"
    )

    with pytest.raises(VectorStoreError):
        await ensure_collection()
