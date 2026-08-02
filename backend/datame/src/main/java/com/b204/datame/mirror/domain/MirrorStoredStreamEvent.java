package com.b204.datame.mirror.domain;

/**
 * Redis Stream 레코드 ID와 SSE payload를 묶은 모델이다.
 *
 * <p>레코드 ID를 SSE 이벤트 ID로 전달한다. 재연결한 클라이언트는 Last-Event-ID를 보내
 * 마지막 수신 이벤트 바로 다음부터 이어받을 수 있다.</p>
 */
public record MirrorStoredStreamEvent(
        String eventId,
        MirrorStreamEvent event
) {

    public MirrorStoredStreamEvent {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId is required.");
        }
        if (event == null) {
            throw new IllegalArgumentException("event is required.");
        }
    }
}
