package com.b204.datame.mirror.domain;

import java.util.Arrays;

public enum MirrorGenerationStatus {

    PENDING,
    PROCESSING,
    STREAMING,
    COMPLETED,
    FAILED,
    CANCELLED;

    public String wireValue() {
        return name();
    }

    public static MirrorGenerationStatus fromWireValue(String value) {
        return Arrays.stream(values())
                .filter(status -> status.name().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("지원하지 않는 생성 상태입니다: " + value));
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }
}
