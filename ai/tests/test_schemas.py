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
        ({"type": "done", "content": "나는", "usage": {"input": 1, "output": 2}}, DoneEvent),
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
    "conversationStyleSummary": "상대의 말을 먼저 받아주고 질문으로 대화를 이어갑니다.",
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
        {"conversationStyleSummary": "가" * 101},  # maxLength 초과
    ],
)
def test_profile_제약_위반_거부(override: dict) -> None:
    assert AnalysisProfile.model_validate(PROFILE)
    with pytest.raises(ValidationError):
        AnalysisProfile.model_validate({**PROFILE, **override})


MIRROR_REQUEST = {
    "chatId": 1,
    "userId": 2,
    "question": "나는 왜 이 사람에게만 말이 길어질까?",
    "profile": {
        "aiSummary": "질문으로 대화를 여는 사람",
        "scores": {
            "stableRelationship": 70,
            "preferenceEnergy": 55,
            "reaction": 80,
            "replySpeed": 40,
            "participationRate": 65,
            "expression": 50,
        },
        "styleSamples": ["아니 근데"],
        "wordHabits": ["ㄹㅇ"],
    },
    "history": [{"role": "user", "content": "안녕"}],
    "retrieval": {"topK": 5},
}


@pytest.mark.parametrize(
    "override",
    [
        {"retrieval": {"topK": 0}},
        {"retrieval": {"topK": 21}},
        {"history": [{"role": "user", "content": "x"}] * 11},
        {"question": ""},
    ],
)
def test_mirror_request_제약_위반_거부(override: dict) -> None:
    assert MirrorChatMessageRequest.model_validate(MIRROR_REQUEST)
    with pytest.raises(ValidationError):
        MirrorChatMessageRequest.model_validate({**MIRROR_REQUEST, **override})