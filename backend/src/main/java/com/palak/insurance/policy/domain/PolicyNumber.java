package com.palak.insurance.policy.domain;

/** Human-facing policy reference, e.g. POL-000042. */
public record PolicyNumber(String value) {

    public PolicyNumber {
        if (value == null || !value.matches("POL-\\d{6,}")) {
            throw new IllegalArgumentException("Invalid policy number: " + value);
        }
    }

    public static PolicyNumber forId(long id) {
        return new PolicyNumber("POL-%06d".formatted(id));
    }

    @Override
    public String toString() {
        return value;
    }
}
