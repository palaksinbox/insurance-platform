package com.palak.insurance.claims;

import com.palak.insurance.claims.domain.Claim;
import com.palak.insurance.claims.domain.ClaimStatus;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.error.LimitExceededException;
import com.palak.insurance.shared.error.NotCoveredException;
import com.palak.insurance.shared.money.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaimTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);
    private static final Money LIMIT = Money.of(300_000);

    private Claim reported() {
        return Claim.report(42L, "POL-000042", TODAY.minusDays(5), TODAY,
                "Rear-ended at a signal", Money.of(45_000), true);
    }

    @Test
    void reportedClaimStartsAsReported() {
        Claim c = reported();
        assertThat(c.status()).isEqualTo(ClaimStatus.REPORTED);
        assertThat(c.reportedOn()).isEqualTo(TODAY);
        assertThat(c.approvedAmount()).isEmpty();
    }

    @Test
    void lossOutsideCoverIsRejected() {
        assertThatThrownBy(() -> Claim.report(42L, "POL-000042", TODAY.minusDays(5), TODAY,
                "Dent", Money.of(5_000), false))
                .isInstanceOf(NotCoveredException.class)
                .hasMessageContaining("not in force");
    }

    @Test
    void futureLossIsRejected() {
        assertThatThrownBy(() -> Claim.report(42L, "POL-000042", TODAY.plusDays(1), TODAY,
                "Dent", Money.of(5_000), true))
                .isInstanceOf(NotCoveredException.class)
                .hasMessageContaining("future");
    }

    @Test
    void approvedThenPaidThenClosed() {
        Claim c = reported();
        c.approve(Money.of(40_000), LIMIT);
        c.pay();
        c.close();

        assertThat(c.status()).isEqualTo(ClaimStatus.CLOSED);
        assertThat(c.approvedAmount()).contains(Money.of(40_000));
    }

    @Test
    void cannotApproveMoreThanClaimed() {
        Claim c = reported();
        assertThatThrownBy(() -> c.approve(Money.of("45000.01"), LIMIT))
                .isInstanceOf(LimitExceededException.class)
                .hasMessageContaining("claimed");
        assertThat(c.status()).isEqualTo(ClaimStatus.REPORTED);
    }

    @Test
    void cannotApproveAboveCoverageLimit() {
        Claim c = Claim.report(42L, "POL-000042", TODAY, TODAY, "Total loss", Money.of(900_000), true);
        assertThatThrownBy(() -> c.approve(Money.of(400_000), LIMIT))
                .isInstanceOf(LimitExceededException.class)
                .hasMessageContaining("coverage limit");
    }

    @Test
    void exactlyTheLimitIsAllowed() {
        Claim c = Claim.report(42L, "POL-000042", TODAY, TODAY, "Total loss", Money.of(900_000), true);
        c.approve(LIMIT, LIMIT);
        assertThat(c.approvedAmount()).contains(LIMIT);
    }

    @Test
    void deniedClaimIsNeverPaid() {
        Claim c = reported();
        c.deny();
        assertThatThrownBy(c::pay).isInstanceOf(InvalidTransitionException.class);
        c.close();
        assertThat(c.status()).isEqualTo(ClaimStatus.CLOSED);
        assertThat(c.approvedAmount()).isEmpty();
    }

    @Test
    void numberIsAssignedOnlyOnce() {
        Claim c = reported();
        c.assignNumber("CLM-000001");
        assertThatThrownBy(() -> c.assignNumber("CLM-000002")).isInstanceOf(IllegalStateException.class);
        assertThat(c.claimNumber()).isEqualTo("CLM-000001");
    }

    @ParameterizedTest(name = "{0} -> {1} allowed = {2}")
    @CsvSource({
            "REPORTED, APPROVED, true",
            "REPORTED, DENIED, true",
            "REPORTED, PAID, false",
            "APPROVED, PAID, true",
            "APPROVED, CLOSED, false",
            "DENIED, PAID, false",
            "DENIED, CLOSED, true",
            "PAID, CLOSED, true",
            "CLOSED, REPORTED, false"
    })
    void transitions(ClaimStatus from, ClaimStatus to, boolean allowed) {
        assertThat(from.canMoveTo(to)).isEqualTo(allowed);
    }
}
