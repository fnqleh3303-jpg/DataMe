"""JSON Schema 와 Pydantic 모델의 판정 일치 검증.

contracts/ai-schemas/ 는 팀 공유 계약이고 app/schemas/ 는 런타임에 실제로
동작하는 구현이다. 둘은 서로를 참조하지 않으므로 조용히 어긋날 수 있다.
같은 fixture 를 양쪽에 통과시켜 판정이 갈리는 지점을 드러낸다.
"""

import json
from collections.abc import Callable
from pathlib import Path
from typing import Any

import pytest
from jsonschema import Draft7Validator
from pydantic import ValidationError

from app.schemas.analysis import (
    AnalysisQueueMessage,
    AnalysisResultCallback,
    AnalysisStatusCallback,
)
from app.schemas.mirror import MirrorChatMessageRequest, stream_event_adapter
from app.schemas.persona import PersonaChatMessageRequest
from app.schemas.public_chat import PublicChatSummaryRequest

_AI_ROOT = Path(__file__).resolve().parent.parent
CONTRACTS_DIR = _AI_ROOT / "contracts" / "ai-schemas"
FIXTURES_DIR = _AI_ROOT / "tests" / "fixtures"

VALIDATORS: dict[str, Callable[[Any], object]] = {
    "analysis-queue-message": AnalysisQueueMessage.model_validate,
    "analysis-status-callback": AnalysisStatusCallback.model_validate,
    "analysis-result-callback": AnalysisResultCallback.model_validate,
    "mirror-chat-message.request": MirrorChatMessageRequest.model_validate,
    "mirror-chat-message.stream-event": stream_event_adapter.validate_python,
    "persona-chat-message.request": PersonaChatMessageRequest.model_validate,
    "public-chat-summary.request": PublicChatSummaryRequest.model_validate,
}   

CONTRACTS = sorted(VALIDATORS)


def _load(path: Path) -> Any:
    return json.loads(path.read_text(encoding="utf-8"))


def _schema_accepts(contract: str, payload: Any) -> bool:
    schema = _load(CONTRACTS_DIR / f"{contract}.schema.json")
    return Draft7Validator(schema).is_valid(payload)


def _model_accepts(contract: str, payload: Any) -> bool:
    try:
        VALIDATORS[contract](payload)
    except ValidationError:
        return False
    return True


def _fixture(contract: str, kind: str) -> Any:
    return _load(FIXTURES_DIR / f"{contract}.{kind}.json")


# --- 파일 구성 ---


def test_계약별_schema_와_fixture_가_모두_존재한다() -> None:
    for contract in CONTRACTS:
        assert (CONTRACTS_DIR / f"{contract}.schema.json").is_file()
        assert (FIXTURES_DIR / f"{contract}.valid.json").is_file()
        assert (FIXTURES_DIR / f"{contract}.invalid.json").is_file()


def test_검증기가_정의되지_않은_schema_가_없다() -> None:
    schema_files = {
        p.name.removesuffix(".schema.json") for p in CONTRACTS_DIR.glob("*.schema.json")
    }

    assert schema_files == set(CONTRACTS)


# --- 정상 fixture ---


@pytest.mark.parametrize("contract", CONTRACTS)
def test_정상_fixture_는_양쪽_모두_통과(contract: str) -> None:
    payload = _fixture(contract, "valid")

    assert _schema_accepts(contract, payload)
    assert _model_accepts(contract, payload)


# --- 실패 fixture ---


@pytest.mark.parametrize("contract", CONTRACTS)
def test_실패_fixture_는_양쪽_모두_거부(contract: str) -> None:
    payload = _fixture(contract, "invalid")

    assert not _schema_accepts(contract, payload)
    assert not _model_accepts(contract, payload)


# --- 판정 일치 ---


@pytest.mark.parametrize("contract", CONTRACTS)
@pytest.mark.parametrize("kind", ["valid", "invalid"])
def test_판정_일치(contract: str, kind: str) -> None:
    payload = _fixture(contract, kind)

    assert _schema_accepts(contract, payload) == _model_accepts(contract, payload)


# --- 알려진 차이 ---


def test_snake_case_입력은_판정이_갈린다() -> None:
    """populate_by_name=True 로 인한 의도된 차이.

    JSON Schema 는 additionalProperties: false 로 거부하지만 Pydantic 은
    필드명 그대로도 받는다. BE 가 실수로 snake_case 를 보내면 계약 위반이
    검출되지 않으므로, 엄격히 맞추려면 populate_by_name 을 끈다.
    """
    payload = {"job_id": 1, "user_id": 2, "relation_id": 3, "owner_name": "홍길동"}

    assert not _schema_accepts("analysis-queue-message", payload)
    assert _model_accepts("analysis-queue-message", payload)
