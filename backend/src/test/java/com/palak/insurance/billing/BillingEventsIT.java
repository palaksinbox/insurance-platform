package com.palak.insurance.billing;

import com.palak.insurance.billing.application.BillingService;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.events.PolicyIssued;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class BillingEventsIT extends PostgresIntegrationTest {

    @Autowired
    BillingService billing;
    @Autowired
    ApplicationEventPublisher events;
    @Autowired
    TransactionTemplate tx;

    @Test
    void repeatedPolicyIssuedEventCreatesNoDuplicateInvoices() {
        Policy policy = issuedPolicy("Meera Iyer", PaymentPlan.MONTHLY, LocalDate.now());
        assertThat(billing.invoicesFor(policy.getId())).hasSize(12);

        PolicyIssued again = new PolicyIssued(policy.getId(), "POL-X", policy.annualPremium(),
                PaymentPlan.MONTHLY, LocalDate.now());
        tx.executeWithoutResult(s -> events.publishEvent(again));
        tx.executeWithoutResult(s -> events.publishEvent(again));

        assertThat(billing.invoicesFor(policy.getId())).hasSize(12);
    }

    @Test
    void payingAnInvoiceMarksItPaid() {
        Policy policy = issuedPolicy("Arjun Shah", PaymentPlan.MONTHLY, LocalDate.now());
        var first = billing.invoicesFor(policy.getId()).getFirst();

        billing.pay(first.getId());

        assertThat(billing.invoicesFor(policy.getId()).getFirst().status().name()).isEqualTo("PAID");
    }
}
