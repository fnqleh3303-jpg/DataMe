"""입출력 계약 모델 검증.

contracts/ai-schemas/ 의 제약이 Pydantic 모델에 반영됐는지 확인한다.
"""

import pytest
from pydantic import ValidationError

from app.schemas.analysis import (
    AnalysisErrorCode,
    AnalysisProfile,
    AnalysisQueueMessage,
    AnalysisStatusCallback,
)
from app.schemas.mirror import (
    DoneEvent,
    ErrorEvent,
    MirrorChatMessageRequest,
    TokenEvent,
    stream_event_adapter,
)

# --- stream-event 타입 판별 ---


@pytest.mark.parametrize(
    ("payload", "expected"),
    [
        ({"type": "token", "delta": "나"}, TokenEvent),
        (
            {"type": "done", "content": "나는", "usage": {"input": 1, "output": 2}},
            DoneEvent,
        ),
        ({"type": "error", "errorCode": "LLM_FAILED", "message": "실패"}, ErrorEvent),
    ],
)
def test_stream_event_판별(payload: dict, expected: type) -> None:
    assert isinstance(stream_event_adapter.validate_python(payload), expected)


@pytest.mark.parametrize(
    "payload",
    [
        {"type": "done", "content": "x"},  # usage 누락
        {"type": "token", "delta": "a", "content": "b"},  # 정의되지 않은 필드
        {"type": "unknown", "delta": "a"},  # 알 수 없는 type
    ],
)
def test_stream_event_거부(payload: dict) -> None:
    with pytest.raises(ValidationError):
        stream_event_adapter.validate_python(payload)


# --- 정의되지 않은 필드 거부 ---

QUEUE_MESSAGE = {"jobId": 1, "userId": 2, "relationId": 3, "ownerName": "민서"}


def test_정의되지_않은_필드_거부() -> None:
    assert AnalysisQueueMessage.model_validate(QUEUE_MESSAGE)
    with pytest.raises(ValidationError):
        AnalysisQueueMessage.model_validate({**QUEUE_MESSAGE, "unexpected": "x"})


# --- status-callback 조건부 필수 ---

FAILED = {"jobId": 1, "status": "FAILED", "progress": 40}
RUNNING = {"jobId": 1, "status": "PARSING", "progress": 10}


def test_failed_는_오류_필드_필수() -> None:
    parsed = AnalysisStatusCallback.model_validate(
        {**FAILED, "errorCode": "PARSE_FAILED", "errorMessage": "형식 오류"}
    )
    assert parsed.error_code is AnalysisErrorCode.PARSE_FAILED

    with pytest.raises(ValidationError):
        AnalysisStatusCallback.model_validate(FAILED)


def test_failed_아니면_오류_필드_금지() -> None:
    assert AnalysisStatusCallback.model_validate(RUNNING).error_code is None

    with pytest.raises(ValidationError):
        AnalysisStatusCallback.model_validate(
            {**RUNNING, "errorCode": "PARSE_FAILED", "errorMessage": "x"}
        )


# --- 값 제약 ---

PROFILE = {
    "conversationType": "공감으로 분위기를 여는 사람",
    "conversationTypeIntro": "상대의 말을 먼저 받아주고 질문으로 대화를 이어갑니다.",
    "preferenceEnergy": 55,
    "reaction": 80,
    "replySpeed": 40,
    "participationRate": 65,
    "expression": 49,
}


@pytest.mark.parametrize(
    "override",
    [
        {"reaction": 50},  # 중립값 금지
        {"reaction": 101},  # 상한 초과
        {"reaction": -1},  # 하한 미만
        {"conversationType": "가" * 31},  # maxLength 초과
        {"conversationTypeIntro": "가" * 101},
    ],
)
def test_profile_제약_위반_거부(override: dict) -> None:
    assert AnalysisProfile.model_validate(PROFILE)
    with pytest.raises(ValidationError):
        AnalysisProfile.model_validate({**PROFILE, **override})


MIRROR_REQUEST = {
    "userMessageId": 9001,
    "chatId": 501,
    "userId": 77,
    "question": "나는 왜 이 사람에게만 말이 길어질까?",
    "profile": {
        "conversationType": "질문으로 대화를 여는 사람",
        "scores": {
            "stableRelationship": 70,
            "preferenceEnergy": 55,
            "reaction": 80,
            "replySpeed": 40,
            "participationRate": 65,
            "expression": 50,
        },
        "wordHabits": ["ㄹㅇ"],
    },
    "history": [{"role": "user", "content": "안녕"}],
}


@pytest.mark.parametrize(
    "override",
    [
        {"history": [{"role": "user", "content": "x"}] * 11},
        {"question": ""},
        {"profile": {**MIRROR_REQUEST["profile"], "conversationType": "가" * 31}},
    ],
)
def test_mirror_request_제약_위반_거부(override: dict) -> None:
    assert MirrorChatMessageRequest.model_validate(MIRROR_REQUEST)
    with pytest.raises(ValidationError):
        MirrorChatMessageRequest.model_validate({**MIRROR_REQUEST, **override})


from app.schemas.persona import PersonaChatMessageRequest, relation_name

PERSONA_REQUEST = {
    "userMessageId": 9101,
    "chatId": 501,
    "ownerId": 77,
    "relationIds": [2, 3],
    "question": "너 매운 거 좋아했었나?",
    "relation": {"relationName": "대학 동기", "isCustom": True},
    "visitor": {"isAnonymous": True, "displayName": None},
    "persona": {
        "conversationType": "공감 폭주 골든 리트리버형",
        "spectrum": {
            "stableRelationship": 68,
            "preferenceEnergy": 55,
            "reaction": 81,
            "replySpeed": 72,
            "participationRate": 64,
            "expression": 45,
        },
        "wordHabits": ["ㄹㅇ"],
    },
    "history": [{"role": "user", "content": "안녕"}],
}


@pytest.mark.parametrize(
    "override",
    [
        {"relationIds": []},
        {"question": ""},
        {"history": [{"role": "user", "content": "x"}] * 11},
        {"visitor": {"isAnonymous": False, "displayName": "가" * 41}},
    ],
)
def test_persona_request_제약_위반_거부(override: dict) -> None:
    with pytest.raises(ValidationError):
        PersonaChatMessageRequest.model_validate({**PERSONA_REQUEST, **override})


def test_관계명_매핑() -> None:
    """relation_type 테이블 값에 대응한다."""

    assert relation_name(1) == "종합"
    assert relation_name(2) == "친구"
    assert relation_name(3) == "연인"
    assert relation_name(4) == "가족"
    assert relation_name(5) == "동료"
    assert relation_name(6) == "기타"


def test_모르는_관계_id는_그대로_표기한다() -> None:
    """relation_type 값이 추가돼도 예외 없이 동작해야 한다."""

    assert relation_name(99) == "관계99"
