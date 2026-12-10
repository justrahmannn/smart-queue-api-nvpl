package com.projectlab.queue;

import com.fasterxml.jackson.annotation.JsonValue;

public enum CustomerStatus {
    WAITING("Waiting"),
    SERVING("Serving"),
    COMPLETED("Completed");

    private final String value;

    CustomerStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
