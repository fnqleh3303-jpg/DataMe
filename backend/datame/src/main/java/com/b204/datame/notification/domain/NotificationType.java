package com.b204.datame.notification.domain;

/**
 * 알림 유형.
 *
 * 분석 완료 알림 때문에 브랜치 3에서 먼저 만든다.
 * 다른 도메인 알림은 담당자가 정해지면 여기에 값을 더한다.
 */
public enum NotificationType {

    // 채팅 분석이 끝나 새 프로필이 반영됐다.
    ANALYSIS_COMPLETED,

    // 분석이 실패했다.
    ANALYSIS_FAILED,

    // 공개 대화 생성
    PUBLIC_REQUEST_PENDING,
    // 공개 대화 승인
    PUBLIC_REQUEST_APPROVE,
    // 공개 대화 거절
    PUBLIC_REQUEST_REJECT,

    // 다른 사용자가 나를 새로 팔로우했다.
    NEW_FOLLOW,

    // 다른 사용자가 내 AI와 새 대화를 만들었다.
    PERSONA_CHAT_STARTED
}
