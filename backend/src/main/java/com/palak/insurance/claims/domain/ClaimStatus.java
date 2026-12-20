package com.palak.insurance.claims.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 *   REPORTED -> APPROVED -> PAID -> CLOSED
 *            \-> DENIED  ---------> CLOSED     (a denied claim is never paid)
 */
public enum ClaimStatus {
    REPORTED, APPROVED, DENIED, PAID, CLOSED;

    public Set<ClaimStatus> allowedNext() {
        return switch (this) {
            case REPORTED -> EnumSet.of(APPROVED, DENIED);
            case APPROVED -> EnumSet.of(PAID);
            case DENIED, PAID -> EnumSet.of(CLOSED);
            case CLOSED -> EnumSet.noneOf(ClaimStatus.class);
        };
    }

    public boolean canMoveTo(ClaimStatus next) {
        return allowedNext().contains(next);
    }
}
