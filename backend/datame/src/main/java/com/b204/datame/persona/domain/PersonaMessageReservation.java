package com.b204.datame.persona.domain;

/**
 * 방문자 메시지 저장과 응답 생성 임대를 원자적으로 처리한 결과다.
 *
 * <p>CREATED만 스트림을 열 수 있다. REPLAY는 같은 Idempotency-Key로 이미 접수된 요청이며 최초
 * 요청이 만든 방문자 메시지 ID를 돌려준다. BUSY는 같은 대화의 다른 응답이 아직 생성 중이라는
 * 뜻이며, 두 경우 모두 메시지를 새로 저장하지 않는다.</p>
 *
 * <p>{@code userMessageId}는 세 상태에서 모두 의미가 있다. CREATED는 방금 발급한 ID, REPLAY는
 * 최초 요청이 만든 ID, BUSY는 지금 생성 중인 ID다.</p>
 */
public record PersonaMessageReservation(
        Status status,
        long userMessageId
) {

    public PersonaMessageReservation {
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
