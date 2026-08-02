package com.b204.datame.mirror.domain;

/**
 * 사용자 메시지 접수와 AI 생성 작업 예약을 원자적으로 처리한 결과다.
 *
 * <p>REPLAY는 최초 요청이 만든 작업을 반환한다. BUSY는 현재 활성 작업을 반환하며
 * 사용자 메시지를 추가로 저장하지 않는다.</p>
 */
public record MirrorGenerationReservation(
        Status status,
        long userMessageId
) {

    public MirrorGenerationReservation {
        if (status == null) {
            throw new IllegalArgumentException("status is required.");
        }
        if (userMessageId <= 0) {
            throw new IllegalArgumentException("userMessageId must be positive.");
        }
    }

    public enum Status {
        CREATED,
        REPLAY,
        BUSY
    }
}
