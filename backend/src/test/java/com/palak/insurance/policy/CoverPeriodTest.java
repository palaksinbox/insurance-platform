package com.palak.insurance.policy;

import com.palak.insurance.policy.domain.CoverPeriod;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CoverPeriodTest {

    private final LocalDate start = LocalDate.of(2026, 12, 1);
    private final CoverPeriod year = CoverPeriod.oneYearFrom(start);

    @Test
    void startIsCoveredEndIsNot() {
        assertThat(year.covers(start)).isTrue();
        assertThat(year.covers(LocalDate.of(2027, 11, 30))).isTrue();
        assertThat(year.covers(LocalDate.of(2027, 12, 1))).isFalse();
        assertThat(year.covers(start.minusDays(1))).isFalse();
    }

    @Test
    void cancellationEndsCoverEarlyButKeepsEarlierDatesCovered() {
        CoverPeriod cut = year.endingNoLaterThan(LocalDate.of(2027, 3, 1));

        assertThat(cut.covers(LocalDate.of(2027, 2, 28))).isTrue();
        assertThat(cut.covers(LocalDate.of(2027, 3, 1))).isFalse();
    }

    @Test
    void cancellationAfterExpiryChangesNothing() {
        assertThat(year.endingNoLaterThan(LocalDate.of(2028, 1, 1))).isEqualTo(year);
    }

    @Test
    void cannotEndBeforeItStarts() {
        assertThatThrownBy(() -> new CoverPeriod(start, start.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
