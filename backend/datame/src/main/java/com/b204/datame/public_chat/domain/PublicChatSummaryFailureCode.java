package com.b204.datame.public_chat.domain;

/** 공개 대화 제목·요약 생성이 실패한 원인이다. 민감한 원문 대신 이 코드만 저장한다. */
public enum PublicChatSummaryFailureCode {
    /** BE-AI 내부 인증 키가 없거나 일치하지 않는다. */
    AUTHENTICATION_FAILED,

    /** BE 요청 본문이 AI 계약을 위반해 거부되었다. */
    INVALID_REQUEST,

    /** AI 제공자의 호출 한도를 초과했다. */
    RATE_LIMITED,

    /** AI 제공자가 제목·요약 생성에 실패했다. */
    GENERATION_FAILED,

    /** 제한 시간 안에 AI 응답을 받지 못했다. */
    AI_TIMEOUT,

    /** AI 서버에 연결하지 못했거나 연결이 중단되었다. */
    CONNECTION_FAILED,

    /** AI 응답 본문을 계약 모델로 해석할 수 없다. */
    INVALID_RESPONSE,

    /** AI 응답의 공개 요청 ID가 원래 요청과 다르다. */
    RESPONSE_ID_MISMATCH,

    /** 요약 전용 실행기와 대기열이 모두 차서 작업을 받지 못했다. */
    EXECUTOR_REJECTED,

    /** 요청 또는 공개 대화의 상태가 요약을 생성할 수 있는 상태가 아니다. */
    INVALID_TARGET,

    /** 분류되지 않은 BE 내부 처리 오류가 발생했다. */
    INTERNAL_ERROR
}
