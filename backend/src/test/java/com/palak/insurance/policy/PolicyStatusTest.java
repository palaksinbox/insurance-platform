package com.palak.insurance.policy;

import com.palak.insurance.policy.domain.PolicyStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.palak.insurance.policy.domain.PolicyStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class PolicyStatusTest {

    @ParameterizedTest(name = "{0} -> {1} allowed = {2}")
    @CsvSource({
            "DRAFT, QUOTED, true",
            "DRAFT, BOUND, false",
            "DRAFT, ISSUED, false",
            "QUOTED, QUOTED, true",
            "QUOTED, BOUND, true",
            "QUOTED, ISSUED, false",
            "BOUND, ISSUED, true",
            "BOUND, CANCELLED, true",
            "BOUND, QUOTED, false",
            "ISSUED, CANCELLED, true",
            "ISSUED, EXPIRED, true",
            "ISSUED, BOUND, false",
            "CANCELLED, ISSUED, false",
            "EXPIRED, ISSUED, false"
    })
    void transitions(PolicyStatus from, PolicyStatus to, boolean allowed) {
        assertThat(from.canMoveTo(to)).isEqualTo(allowed);
    }

    @Test
    void cancelledAndExpiredAreTerminal() {
        assertThat(CANCELLED.isTerminal()).isTrue();
        assertThat(EXPIRED.isTerminal()).isTrue();
        assertThat(ISSUED.isTerminal()).isFalse();
        assertThat(DRAFT.isTerminal()).isFalse();
    }
}
