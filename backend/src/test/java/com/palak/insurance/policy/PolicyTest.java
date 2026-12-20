package com.palak.insurance.policy;

import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.domain.PolicyNumber;
import com.palak.insurance.policy.domain.PolicyStatus;
import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.policy.domain.rating.AutoRatingStrategy;
import com.palak.insurance.policy.events.PolicyIssued;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.error.BusinessRuleException;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.money.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.Year;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyTest {

    private static final Year YEAR = Year.of(2026);
    private static final LocalDate START = LocalDate.of(2026, 12, 1);
    private final AutoRatingStrategy rating = new AutoRatingStrategy();

    private Policy draft() {
        return Policy.submit("Asha Verma", ProductType.AUTO, new RiskProfile(22, 2024, 1),
                Money.of(300_000), PaymentPlan.MONTHLY);
    }

    private Policy issued() {
        Policy p = draft();
        p.quote(rating.price(p.riskProfile(), YEAR));
        p.bind();
        p.issue(START, new PolicyNumber("POL-000042"));
        return p;
    }

    @Test
    void newSubmissionIsDraftWithoutPrice() {
        Policy p = draft();
        assertThat(p.status()).isEqualTo(PolicyStatus.DRAFT);
        assertThat(p.premiumBreakdown()).isEmpty();
        assertThat(p.coverPeriod()).isEmpty();
    }

    @Test
    void quoteStoresTheBreakdown() {
        Policy p = draft();
        p.quote(rating.price(p.riskProfile(), YEAR));

        assertThat(p.status()).isEqualTo(PolicyStatus.QUOTED);
        assertThat(p.annualPremium()).isEqualTo(Money.of(22_500));
    }

    @Test
    void issueStartsOneYearOfCoverAndReturnsTheEvent() {
        Policy p = draft();
        p.quote(rating.price(p.riskProfile(), YEAR));
        p.bind();
        PolicyIssued event = p.issue(START, new PolicyNumber("POL-000042"));

        assertThat(p.status()).isEqualTo(PolicyStatus.ISSUED);
        assertThat(p.coverPeriod()).hasValueSatisfying(c -> {
            assertThat(c.start()).isEqualTo(START);
            assertThat(c.end()).isEqualTo(START.plusYears(1));
        });
        assertThat(event.annualPremium()).isEqualTo(Money.of(22_500));
        assertThat(event.paymentPlan()).isEqualTo(PaymentPlan.MONTHLY);
        assertThat(event.policyNumber()).isEqualTo("POL-000042");
    }

    @Test
    void cannotSkipSteps() {
        Policy p = draft();
        assertThatThrownBy(() -> p.issue(START, new PolicyNumber("POL-000001")))
                .isInstanceOf(InvalidTransitionException.class)
                .hasMessageContaining("DRAFT to ISSUED");
        assertThatThrownBy(p::bind).isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void cancelledPolicyStillCoversLossesBeforeCancellation() {
        Policy p = issued();
        p.cancel(LocalDate.of(2027, 3, 1));

        assertThat(p.status()).isEqualTo(PolicyStatus.CANCELLED);
        assertThat(p.covers(LocalDate.of(2027, 2, 15))).isTrue();
        assertThat(p.covers(LocalDate.of(2027, 3, 1))).isFalse();
        assertThat(p.covers(LocalDate.of(2027, 6, 1))).isFalse();
    }

    @Test
    void cannotCancelBeforeCoverStarts() {
        Policy p = issued();
        assertThatThrownBy(() -> p.cancel(START.minusDays(1))).isInstanceOf(BusinessRuleException.class);
        assertThat(p.status()).isEqualTo(PolicyStatus.ISSUED);
    }

    @Test
    void neverIssuedPolicyCoversNothing() {
        Policy p = draft();
        assertThat(p.covers(START)).isFalse();
    }

    @Test
    void cancelledPolicyCannotBeEdited() {
        Policy p = issued();
        p.cancel(START.plusMonths(1));
        assertThatThrownBy(() -> p.rename("New Name", p.getVersion() == null ? 0 : p.getVersion()))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void holderNameIsRequired() {
        assertThatThrownBy(() -> Policy.submit(" ", ProductType.AUTO, new RiskProfile(30, 2020, 0),
                Money.of(100_000), PaymentPlan.ANNUAL)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void coverageLimitMustBePositive() {
        assertThatThrownBy(() -> Policy.submit("A", ProductType.AUTO, new RiskProfile(30, 2020, 0),
                Money.ZERO, PaymentPlan.ANNUAL)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void annualPremiumBeforeQuoteIsAnError() {
        assertThatThrownBy(() -> draft().annualPremium()).isInstanceOf(BusinessRuleException.class);
    }
}
