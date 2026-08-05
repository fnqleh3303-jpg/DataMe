package com.b204.datame.public_request.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PublicRequestScopeType {
    MESSAGE("message"),
    PERIOD("period");

    private final String wireValue;

    PublicRequestScopeType(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }

    @JsonCreator
    public static PublicRequestScopeType from(String value) {
        if (value != null) {
            for (PublicRequestScopeType type : values()) {
                if (type.wireValue.equalsIgnoreCase(value.strip())) {
                    return type;
                }
            }
        }
        throw new IllegalArgumentException("scopeType은 message 또는 period여야 합니다.");
    }
}
