package com.b204.datame.mirror.domain;

import java.util.Arrays;

public enum MirrorMessageRole {

    USER("user"),
    AI("ai");

    private final String wireValue;

    MirrorMessageRole(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    public static MirrorMessageRole fromWireValue(String value) {
        return Arrays.stream(values())
                .filter(role -> role.wireValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("지원하지 않는 메시지 역할입니다: " + value));
    }
}
