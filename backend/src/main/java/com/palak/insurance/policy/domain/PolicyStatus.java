package com.palak.insurance.policy.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Policy lifecycle as a state machine.
 *
 *   DRAFT -> QUOTED -> BOUND -> ISSUED -> CANCELLED | EXPIRED
 *             ^  |       \
 *             +--+        -> CANCELLED (customer backs out before cover starts)
 */
public enum PolicyStatus {
    DRAFT, QUOTED, BOUND, ISSUED, CANCELLED, EXPIRED;

    public Set<PolicyStatus> allowedNext() {
        return switch (this) {
            case DRAFT -> EnumSet.of(QUOTED);
            case QUOTED -> EnumSet.of(QUOTED, BOUND);
            case BOUND -> EnumSet.of(ISSUED, CANCELLED);
            case ISSUED -> EnumSet.of(CANCELLED, EXPIRED);
            case CANCELLED, EXPIRED -> EnumSet.noneOf(PolicyStatus.class);
        };
    }

    public boolean canMoveTo(PolicyStatus next) {
        return allowedNext().contains(next);
    }

    public boolean isTerminal() {
        return allowedNext().isEmpty();
    }
}
