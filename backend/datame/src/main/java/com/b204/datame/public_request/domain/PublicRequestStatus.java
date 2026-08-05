package com.b204.datame.public_request.domain;

import com.fasterxml.jackson.annotation.JsonValue;

public enum PublicRequestStatus {
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected");

    private final String wireValue;

    PublicRequestStatus(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }
}
