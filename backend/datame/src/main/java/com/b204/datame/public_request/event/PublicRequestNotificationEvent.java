package com.b204.datame.public_request.event;

import com.b204.datame.public_request.domain.PublicRequestStatus;

/** 공개 대화 요청의 생성 또는 응답 결과를 알림 모듈에 전달한다. */
public record PublicRequestNotificationEvent(
        Long requestId,
        Long personaChatId,
        Long actorUserId,
        Long recipientUserId,
        String actorName,
        boolean anonymousActor,
        PublicRequestStatus status
) {
}
