package com.b204.datame.persona.ai;

/**
 * FastAPI 스트림을 소비하는 쪽이 구현한다.
 *
 * <p>토큰이 도착한 즉시 호출되므로 이 안에서 오래 걸리는 작업을 하면 그만큼 화면에 글자가 늦게
 * 찍힌다. 방문자 연결이 끊겨 전송에 실패해도 소비를 멈추지 않는다. 화면을 떠나도 답변은 끝까지
 * 받아 저장해야 대화 이력이 질문만 남은 상태로 끊기지 않는다.</p>
 *
 * <p>소비를 멈추는 기준은 {@link #isActive()} 하나뿐이다. 대화가 삭제되거나 응답 생성 임대를
 * 잃은 경우에만 false가 된다.</p>
 */
public interface PersonaAiStreamHandler {

    /** 토큰 조각 하나를 전달한다. 전송 실패는 구현체가 흡수하고 예외를 올리지 않는다. */
    void onToken(String delta);

    /** 완성된 답변 전문을 전달한다. FastAPI가 done 이벤트로 준 content다. */
    void onDone(String content);

    /**
     * 스트림 소비를 계속할지 확인한다.
     *
     * <p>방문자 연결 상태와 무관하다. 대화가 삭제되었거나 이 방문자 메시지가 응답 생성 임대를
     * 잃은 경우에만 false를 반환한다.</p>
     */
    boolean isActive();
}
