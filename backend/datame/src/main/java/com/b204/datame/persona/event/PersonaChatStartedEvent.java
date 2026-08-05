package com.b204.datame.persona.event;

/** 다른 사용자가 프로필 주인의 AI와 새 대화를 만든 결과를 알림 도메인에 전달한다. */
public record PersonaChatStartedEvent(
        Long personaChatId,
        Long ownerUserId,
        Long visitorUserId,
        String visitorNickname,
        boolean anonymous
) {
}
