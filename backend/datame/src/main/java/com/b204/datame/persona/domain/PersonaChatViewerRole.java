package com.b204.datame.persona.domain;

/**
 * 대화를 조회하는 사람이 그 대화에서 어느 쪽인지 나타낸다.
 *
 * <p>상세 조회(PERSONA-005)는 주인과 방문자가 모두 열 수 있지만 할 수 있는 일이 다르다.
 * 질문을 보낼 수 있는 쪽은 방문자뿐이므로(PERSONA-006), FE가 입력창을 띄울지 판단할 근거가
 * 필요하다. 응답에 실어 보내는 값이다.</p>
 *
 * <p>메시지를 쓴 주체를 뜻하는 {@link PersonaMessageRole}과 다르다. 이쪽은 대화 참여자의
 * 위치이고, 저쪽은 메시지 한 건의 발신자다. AI가 주인을 흉내내 답하더라도 주인은 이 대화에
 * 메시지를 쓰지 않는다.</p>
 */
public enum PersonaChatViewerRole {

    /** 페르소나의 주인. 대화를 열람만 할 수 있다. */
    OWNER("owner"),

    /** 대화를 시작한 방문자. 질문을 계속 보낼 수 있다. */
    VISITOR("visitor");

    private final String wireValue;

    PersonaChatViewerRole(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    /**
     * 조회자가 이 대화에서 어느 쪽인지 판정한다.
     *
     * <p>식별자만 비교하므로 지연 로딩 프록시를 초기화하지 않는다.</p>
     *
     * <p>참여자가 아닌 조회는 리포지토리 질의에서 이미 걸러진다. 여기의 예외는 그 전제가
     * 깨졌을 때 조용히 잘못된 역할을 내려보내지 않도록 두는 방어선이다.</p>
     *
     * @throws IllegalArgumentException 조회자가 주인도 방문자도 아닌 경우
     */
    public static PersonaChatViewerRole of(PersonaChat personaChat, long viewerId) {
        if (personaChat.getOwnerId() == viewerId) {
            return OWNER;
        }
        if (personaChat.getVisitorId() != null && personaChat.getVisitorId() == viewerId) {
            return VISITOR;
        }
        throw new IllegalArgumentException("대화의 참여자가 아닙니다. viewerId=" + viewerId);
    }
}
