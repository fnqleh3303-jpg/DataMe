package com.b204.datame.persona.dto.req;

import com.b204.datame.persona.exception.PersonaErrorCode;
import com.b204.datame.persona.exception.PersonaException;

/**
 * 대화 목록을 어느 쪽에서 보는지 나타내는 {@code type} 질의 파라미터다.
 *
 * <p>PERSONA-003과 PERSONA-004는 같은 엔드포인트를 이 값으로 가른다. 조회하는 컬럼과 인덱스가
 * 달라지므로 문자열을 서비스까지 들고 가지 않고 여기서 한 번에 확정한다.</p>
 *
 * <p>방향을 뒤집기 쉬우니 주의한다. 대화는 언제나 방문자가 만들고 주인이 받는다.
 * 따라서 {@code receive}는 내가 주인인 대화, {@code send}는 내가 방문자인 대화다.</p>
 */
public enum PersonaChatListType {

    /** 내가 받은 대화. 내가 주인(owner)이고 상대가 방문자다. */
    RECEIVE("receive"),

    /** 내가 보낸 대화. 내가 방문자(visitor)이고 상대가 주인이다. */
    SEND("send");

    private final String wireValue;

    PersonaChatListType(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    /**
     * 질의 파라미터 문자열을 유형으로 바꾼다.
     *
     * <p>누락과 잘못된 값을 같은 오류로 묶는다. 둘 다 FE가 요청을 다시 만들어야 하는 상황이라
     * 구분해도 대응이 달라지지 않는다.</p>
     *
     * <p>앞뒤 공백과 대소문자는 받아들인다. 링크를 손으로 만들다 생기는 차이일 뿐이고, 허용해도
     * 두 값이 서로 겹치지 않아 모호해지지 않는다.</p>
     *
     * @throws PersonaException 값이 없거나 {@code receive}·{@code send}가 아닌 경우
     */
    public static PersonaChatListType from(String value) {
        if (value == null || value.isBlank()) {
            throw new PersonaException(PersonaErrorCode.INVALID_CHAT_TYPE);
        }

        String normalized = value.strip();
        for (PersonaChatListType type : values()) {
            if (type.wireValue.equalsIgnoreCase(normalized)) {
                return type;
            }
        }
        throw new PersonaException(PersonaErrorCode.INVALID_CHAT_TYPE);
    }
}
