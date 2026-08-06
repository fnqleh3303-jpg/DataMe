package com.b204.datame.public_chat.event;

/** 사람의 공개 승인이 커밋된 뒤 AI 제목·요약 생성을 시작하게 하는 이벤트다. */
public record PublicChatSummaryRequestedEvent(long publicRequestId) {
    public PublicChatSummaryRequestedEvent {
        if (publicRequestId <= 0) {
            throw new IllegalArgumentException("publicRequestId는 양수여야 합니다.");
        }
    }
}
