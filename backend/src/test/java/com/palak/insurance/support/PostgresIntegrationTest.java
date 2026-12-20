package com.palak.insurance.support;

import com.palak.insurance.policy.application.PolicyService;
import com.palak.insurance.policy.application.SubmitPolicyCommand;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.money.Money;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDate;

/**
 * Base for integration tests: the real app against a real PostgreSQL in Docker
 * (Flyway migrations, constraints, locking and SQL all behave as in production).
 * One container is shared by every test class, so the Spring context is reused.
 */
@SpringBootTest
public abstract class PostgresIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected PolicyService policyService;

    protected Policy issuedPolicy(String holder, PaymentPlan plan, LocalDate effective) {
        Policy p = policyService.submit(new SubmitPolicyCommand(holder, ProductType.AUTO,
                new RiskProfile(22, 2024, 1), Money.of(300_000), plan));
        policyService.quote(p.getId());
        policyService.bind(p.getId());
        return policyService.issue(p.getId(), effective);
    }

    protected Policy boundPolicy(String holder) {
        Policy p = policyService.submit(new SubmitPolicyCommand(holder, ProductType.AUTO,
                new RiskProfile(35, 2024, 0), Money.of(300_000), PaymentPlan.MONTHLY));
        policyService.quote(p.getId());
        return policyService.bind(p.getId());
    }
}
