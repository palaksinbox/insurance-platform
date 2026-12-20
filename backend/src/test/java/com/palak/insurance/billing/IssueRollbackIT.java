package com.palak.insurance.billing;

import com.palak.insurance.billing.application.BillingService;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.domain.PolicyStatus;
import com.palak.insurance.policy.events.PolicyIssued;
import com.palak.insurance.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;

import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * If anything reacting to PolicyIssued fails, issuing rolls back:
 * no policy is ever left ISSUED without its invoices.
 */
@Import(IssueRollbackIT.FailingListener.class)
class IssueRollbackIT extends PostgresIntegrationTest {

    @TestConfiguration
    static class FailingListener {
        static final Set<Long> FAIL_FOR_POLICY = ConcurrentHashMap.newKeySet();

        @EventListener
        void on(PolicyIssued event) {
            if (FAIL_FOR_POLICY.contains(event.policyId())) {
                throw new IllegalStateException("simulated billing outage");
            }
        }
    }

    @Autowired
    BillingService billing;

    @Test
    void failureWhileBillingLeavesThePolicyBoundWithNoInvoices() {
        Policy bound = boundPolicy("Rollback Test");
        FailingListener.FAIL_FOR_POLICY.add(bound.getId());

        assertThatThrownBy(() -> policyService.issue(bound.getId(), LocalDate.now()))
                .hasMessageContaining("simulated billing outage");

        assertThat(policyService.get(bound.getId()).status()).isEqualTo(PolicyStatus.BOUND);
        assertThat(billing.invoicesFor(bound.getId())).isEmpty();
    }
}
