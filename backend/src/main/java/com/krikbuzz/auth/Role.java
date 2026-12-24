package com.krikbuzz.auth;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Role {
    FAN("fan"),
    ADMIN("admin");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
