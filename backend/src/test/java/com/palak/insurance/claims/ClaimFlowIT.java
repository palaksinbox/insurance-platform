package com.palak.insurance.claims;

import com.palak.insurance.claims.application.ClaimService;
import com.palak.insurance.claims.application.ClaimService.ReportClaimCommand;
import com.palak.insurance.claims.domain.Claim;
import com.palak.insurance.claims.domain.ClaimStatus;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.domain.RiskLevel;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.error.LimitExceededException;
import com.palak.insurance.shared.error.NotCoveredException;
import com.palak.insurance.shared.money.Money;
import com.palak.insurance.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaimFlowIT extends PostgresIntegrationTest {

    @Autowired
    ClaimService claims;

    private final LocalDate today = LocalDate.now();

    @Test
    void fullFlowFromReportToClose() {
        Policy policy = issuedPolicy("Asha Verma", PaymentPlan.MONTHLY, today.minusDays(60));

        Claim claim = claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(5),
                "Rear-ended at a signal", Money.of(45_000)));
        assertThat(claim.claimNumber()).startsWith("CLM-");
        // day 55 of cover (+15), 15% of limit, reported 5 days after the loss, first claim
        assertThat(claim.riskAssessment()).hasValueSatisfying(r -> {
            assertThat(r.level()).isEqualTo(RiskLevel.LOW);
            assertThat(r.score()).isEqualTo(15);
        });
        assertThat(claim.policyNumber()).isEqualTo(policy.policyNumber().orElseThrow().value());

        assertThatThrownBy(() -> claims.approve(claim.getId(), Money.of(50_000)))
                .isInstanceOf(LimitExceededException.class);

        claims.approve(claim.getId(), Money.of(40_000));
        claims.pay(claim.getId());
        Claim closed = claims.close(claim.getId());

        assertThat(closed.status()).isEqualTo(ClaimStatus.CLOSED);
        assertThat(closed.approvedAmount()).contains(Money.of(40_000));
    }

    @Test
    void cancelledPolicyCoversLossesBeforeCancellationOnly() {
        Policy policy = issuedPolicy("Ravi Kumar", PaymentPlan.ANNUAL, today.minusDays(90));
        policyService.cancel(policy.getId(), today.minusDays(5));

        Claim before = claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(10),
                "Hail damage", Money.of(20_000)));
        assertThat(before.status()).isEqualTo(ClaimStatus.REPORTED);

        assertThatThrownBy(() -> claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(2),
                "Scratch", Money.of(3_000))))
                .isInstanceOf(NotCoveredException.class);
    }

    @Test
    void lossBeforeCoverStartedIsRejected() {
        Policy policy = issuedPolicy("Meera Iyer", PaymentPlan.ANNUAL, today.minusDays(10));

        assertThatThrownBy(() -> claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(20),
                "Old dent", Money.of(5_000))))
                .isInstanceOf(NotCoveredException.class);
    }

    @Test
    void earlyLargeRepeatClaimIsTriagedHighRisk() {
        Policy policy = issuedPolicy("Kiran Rao", PaymentPlan.ANNUAL, today.minusDays(10));
        claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(9), "First", Money.of(5_000)));
        claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(8), "Second", Money.of(5_000)));

        Claim third = claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(7),
                "Total loss", Money.of(200_000)));

        // early (+30) + 67% of limit (+30) + 2 earlier claims (+20) = 80
        Claim reloaded = claims.get(third.getId());
        assertThat(reloaded.riskAssessment()).hasValueSatisfying(r -> {
            assertThat(r.score()).isEqualTo(80);
            assertThat(r.level()).isEqualTo(RiskLevel.HIGH);
            assertThat(r.factors()).hasSize(3);
        });
        assertThat(reloaded.status()).isEqualTo(ClaimStatus.REPORTED);   // advisory: still the adjuster's call
    }

    @Test
    void decisionQueueIsSortedRiskiestFirst() {
        Policy policy = issuedPolicy("Neha Iyer", PaymentPlan.ANNUAL, today.minusDays(200));
        Claim low = claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(1),
                "Cracked mirror", Money.of(3_000)));
        Claim high = claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(45),
                "Major collision", Money.of(250_000)));
        claims.approve(claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(2),
                "Already decided", Money.of(1_000))).getId(), Money.of(1_000));

        var queue = claims.awaitingDecision();

        assertThat(queue).allMatch(c -> c.status() == ClaimStatus.REPORTED);
        assertThat(queue).extracting(c -> c.riskAssessment().map(r -> r.score()).orElse(-1))
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(queue).extracting(Claim::getId).containsSubsequence(high.getId(), low.getId());
    }

    @Test
    void deniedClaimCannotBePaid() {
        Policy policy = issuedPolicy("Arjun Shah", PaymentPlan.ANNUAL, today.minusDays(30));
        Claim claim = claims.report(new ReportClaimCommand(policy.getId(), today.minusDays(1),
                "Suspicious", Money.of(80_000)));

        claims.deny(claim.getId());

        assertThatThrownBy(() -> claims.pay(claim.getId())).isInstanceOf(InvalidTransitionException.class);
        assertThat(claims.close(claim.getId()).approvedAmount()).isEmpty();
    }
}
