package com.palak.insurance.policy.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * The dates a policy protects: from {@code start} (inclusive) to {@code end} (exclusive).
 * Whether a loss is covered is always judged on the date of loss, never on today's status.
 */
public record CoverPeriod(LocalDate start, LocalDate end) {

    public CoverPeriod {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("Cover cannot end (" + end + ") before it starts (" + start + ")");
        }
    }

    public static CoverPeriod oneYearFrom(LocalDate start) {
        return new CoverPeriod(start, start.plusYears(1));
    }

    public boolean covers(LocalDate date) {
        return !date.isBefore(start) && date.isBefore(end);
    }

    /** Cover cut short by a cancellation: ends on the cancellation date if that is earlier. */
    public CoverPeriod endingNoLaterThan(LocalDate cancellationDate) {
        return cancellationDate.isBefore(end) ? new CoverPeriod(start, cancellationDate) : this;
    }
}
