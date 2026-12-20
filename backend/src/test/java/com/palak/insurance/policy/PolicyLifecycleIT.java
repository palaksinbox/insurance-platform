package com.palak.insurance.policy;

import com.palak.insurance.billing.application.BillingService;
import com.palak.insurance.billing.domain.Invoice;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.domain.PolicyStatus;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.money.Money;
import com.palak.insurance.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyLifecycleIT extends PostgresIntegrationTest {

    @Autowired
    BillingService billing;

    @Test
    void issuingPersistsCoverAndCreatesInvoicesThatSumToThePremium() {
        LocalDate start = LocalDate.now().minusDays(10);
        Policy issued = issuedPolicy("Asha Verma", PaymentPlan.MONTHLY, start);

        Policy reloaded = policyService.get(issued.getId());
        assertThat(reloaded.status()).isEqualTo(PolicyStatus.ISSUED);
        assertThat(reloaded.policyNumber()).hasValueSatisfying(n -> assertThat(n.value()).startsWith("POL-"));
        assertThat(reloaded.annualPremium()).isEqualTo(Money.of(22_500));
        assertThat(reloaded.covers(start)).isTrue();

        List<Invoice> invoices = billing.invoicesFor(issued.getId());
        assertThat(invoices).hasSize(12);
        assertThat(Money.sum(invoices.stream().map(Invoice::amount).toList())).isEqualTo(reloaded.annualPremium());
    }

    @Test
    void cannotIssueTwice() {
        Policy issued = issuedPolicy("Ravi Kumar", PaymentPlan.ANNUAL, LocalDate.now());

        assertThatThrownBy(() -> policyService.issue(issued.getId(), LocalDate.now()))
                .isInstanceOf(InvalidTransitionException.class);
        assertThat(billing.invoicesFor(issued.getId())).hasSize(1);
    }

    @Test
    void recentListsNewestFirst() {
        Policy first = boundPolicy("First");
        Policy second = boundPolicy("Second");

        List<Long> ids = policyService.recent().stream().map(Policy::getId).toList();
        assertThat(ids.indexOf(second.getId())).isLessThan(ids.indexOf(first.getId()));
    }
}
