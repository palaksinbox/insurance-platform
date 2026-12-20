package com.palak.insurance.reporting;

import com.palak.insurance.claims.application.ClaimService;
import com.palak.insurance.claims.application.ClaimService.ReportClaimCommand;
import com.palak.insurance.claims.domain.Claim;
import com.palak.insurance.policy.application.SubmitPolicyCommand;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.reporting.application.ReportingService;
import com.palak.insurance.reporting.application.ReportingService.MonthlyLossRatio;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.money.Money;
import com.palak.insurance.support.PostgresIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The report's SQL checked against numbers worked out by hand. */
class ReportingIT extends PostgresIntegrationTest {

    @Autowired
    ReportingService reporting;
    @Autowired
    ClaimService claims;
    @Autowired
    JdbcClient jdbc;

    private final LocalDate monthStart = LocalDate.now().withDayOfMonth(1);

    @BeforeEach
    void cleanTables() {
        jdbc.sql("TRUNCATE claim, invoice, policy RESTART IDENTITY").update();
    }

    /** ₹12,000/year policy (age 35, new car, no accidents) => ₹1,000 premium earned per month. */
    private Policy issuedBasePolicy(LocalDate effective) {
        Policy p = policyService.submit(new SubmitPolicyCommand("Base", ProductType.AUTO,
                new RiskProfile(35, LocalDate.now().getYear() - 1, 0), Money.of(300_000), PaymentPlan.ANNUAL));
        policyService.quote(p.getId());
        policyService.bind(p.getId());
        return policyService.issue(p.getId(), effective);
    }

    @Test
    void lossRatioIsClaimsPaidOverPremiumEarned() {
        Policy a = issuedBasePolicy(monthStart.minusMonths(2));
        issuedBasePolicy(monthStart.minusMonths(2));          // second policy: earned this month = 2 x 1,000

        Claim paid = claims.report(new ReportClaimCommand(a.getId(), monthStart, "Paid claim", Money.of(600)));
        claims.approve(paid.getId(), Money.of(500));
        claims.pay(paid.getId());

        Claim denied = claims.report(new ReportClaimCommand(a.getId(), monthStart, "Denied claim", Money.of(9_000)));
        claims.deny(denied.getId());                            // must not count

        List<MonthlyLossRatio> months = reporting.lossRatioByMonth(1);

        assertThat(months).singleElement().satisfies(m -> {
            assertThat(m.premiumEarned()).isEqualByComparingTo("2000.00");
            assertThat(m.claimsPaid()).isEqualByComparingTo("500.00");
            assertThat(m.lossRatioPercent()).isEqualByComparingTo("25.0");
        });
    }

    @Test
    void cancelledPolicyStopsEarningAfterCancellation() {
        Policy p = issuedBasePolicy(monthStart.minusMonths(3));
        policyService.cancel(p.getId(), monthStart.minusMonths(1));   // cover ended before this month

        assertThat(reporting.lossRatioByMonth(1).getFirst().premiumEarned()).isEqualByComparingTo("0.00");
        assertThat(reporting.lossRatioByMonth(1).getFirst().lossRatioPercent()).isNull();
    }

    @Test
    void dashboardCountsOpenClaims() {
        Policy p = issuedBasePolicy(monthStart.minusMonths(1));
        claims.report(new ReportClaimCommand(p.getId(), monthStart.minusDays(1), "One", Money.of(100)));
        Claim approved = claims.report(new ReportClaimCommand(p.getId(), monthStart.minusDays(1), "Two", Money.of(100)));
        claims.approve(approved.getId(), Money.of(50));

        ReportingService.Dashboard d = reporting.dashboard();

        assertThat(d.openClaims()).isEqualTo(2);
        assertThat(d.claimsAwaitingDecision()).isEqualTo(1);
    }
}
