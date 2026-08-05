package com.b204.datame.persona.domain;

import java.util.Arrays;

/**
 * 친구 AI 대화 메시지를 보낸 쪽이다.
 *
 * <p>{@code wireValue}는 Redis STREAM에 저장하는 값이면서 AI 요청 {@code history[].role}에 그대로
 * 실린다. AI 계약이 {@code "user" | "ai"}만 허용하므로 이름과 저장값을 분리해 둔다.</p>
 *
 * <p>USER는 방문자, AI는 프로필 주인을 흉내낸 답변이다. 주인 본인은 이 대화에 메시지를 쓰지
 * 않으므로 역할이 세 개로 늘어나지 않는다.</p>
 */
public enum PersonaMessageRole {

    USER("user"),
    AI("ai");

    private final String wireValue;

    PersonaMessageRole(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public static PersonaMessageRole fromWireValue(String value) {
        return Arrays.stream(values())
                .filter(role -> role.wireValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("지원하지 않는 메시지 역할입니다: " + value));
    }
}
