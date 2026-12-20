package com.palak.insurance.policy.application;

import com.palak.insurance.policy.domain.CoverPeriod;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.domain.PolicyNumber;
import com.palak.insurance.policy.domain.rating.RatingEngine;
import com.palak.insurance.policy.events.PolicyIssued;
import com.palak.insurance.policy.infrastructure.PolicyRepository;
import com.palak.insurance.shared.error.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;

/**
 * Policy use cases. Orchestration only: load, ask the Policy to do the work, save, publish.
 * The rules themselves live in {@link Policy}.
 */
@Service
public class PolicyService {

    private final PolicyRepository policies;
    private final RatingEngine rating;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PolicyService(PolicyRepository policies, RatingEngine rating,
                         ApplicationEventPublisher events, Clock clock) {
        this.policies = policies;
        this.rating = rating;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public Policy submit(SubmitPolicyCommand cmd) {
        Policy policy = Policy.submit(cmd.holderName(), cmd.product(), cmd.risk(),
                cmd.coverageLimit(), cmd.paymentPlan());
        return policies.save(policy);
    }

    @Transactional
    public Policy quote(Long id) {
        Policy policy = get(id);
        policy.quote(rating.price(policy.product(), policy.riskProfile(), Year.now(clock)));
        return policy;
    }

    @Transactional
    public Policy bind(Long id) {
        Policy policy = get(id);
        policy.bind();
        return policy;
    }

    /**
     * Issues the policy and publishes {@link PolicyIssued}. Billing handles the event
     * synchronously inside this transaction, so if invoicing fails the issue rolls back too.
     */
    @Transactional
    public Policy issue(Long id, LocalDate effectiveDate) {
        Policy policy = get(id);
        PolicyIssued issued = policy.issue(effectiveDate, PolicyNumber.forId(policy.getId()));
        events.publishEvent(issued);
        return policy;
    }

    @Transactional
    public Policy cancel(Long id, LocalDate cancellationDate) {
        Policy policy = get(id);
        policy.cancel(cancellationDate);
        return policy;
    }

    @Transactional
    public Policy rename(Long id, String newHolderName, long expectedVersion) {
        Policy policy = get(id);
        policy.rename(newHolderName, expectedVersion);
        return policy;
    }

    @Transactional(readOnly = true)
    public Policy get(Long id) {
        return policies.findById(id).orElseThrow(() -> new NotFoundException("Policy", id));
    }

    @Transactional(readOnly = true)
    public List<Policy> recent() {
        return policies.findTop100ByOrderByIdDesc();
    }

    /** Public query for other modules: was this policy in force on that date, and up to what limit? */
    @Transactional(readOnly = true)
    public PolicyCoverage coverageOn(Long policyId, LocalDate date) {
        Policy policy = get(policyId);
        return new PolicyCoverage(
                policy.getId(),
                policy.policyNumber().map(PolicyNumber::value).orElse(null),
                policy.coverageLimit(),
                policy.coverPeriod().map(CoverPeriod::start).orElse(null),
                date,
                policy.covers(date));
    }
}
