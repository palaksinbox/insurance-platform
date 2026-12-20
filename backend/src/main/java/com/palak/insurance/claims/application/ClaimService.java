package com.palak.insurance.claims.application;

import com.palak.insurance.claims.domain.Claim;
import com.palak.insurance.claims.domain.ClaimRiskAssessor;
import com.palak.insurance.claims.domain.ClaimStatus;
import com.palak.insurance.claims.infrastructure.ClaimRepository;
import com.palak.insurance.policy.application.PolicyCoverage;
import com.palak.insurance.policy.application.PolicyService;
import com.palak.insurance.shared.error.NotFoundException;
import com.palak.insurance.shared.money.Money;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Claim use cases. Asks the policy module (through its public service, never its table)
 * whether the policy covered the loss date and what the limit is.
 */
@Service
public class ClaimService {

    private final ClaimRepository claims;
    private final PolicyService policies;
    private final Clock clock;
    private final ClaimRiskAssessor riskAssessor = new ClaimRiskAssessor();

    public ClaimService(ClaimRepository claims, PolicyService policies, Clock clock) {
        this.claims = claims;
        this.policies = policies;
        this.clock = clock;
    }

    public record ReportClaimCommand(Long policyId, LocalDate lossDate, String description, Money claimedAmount) {
    }

    @Transactional
    public Claim report(ReportClaimCommand cmd) {
        PolicyCoverage coverage = policies.coverageOn(cmd.policyId(), cmd.lossDate());
        LocalDate today = LocalDate.now(clock);
        Claim claim = Claim.report(cmd.policyId(), coverage.policyNumber(), cmd.lossDate(),
                today, cmd.description(), cmd.claimedAmount(), coverage.covered());

        // triage once at intake: advisory score the adjuster sees; it does not decide anything
        claim.recordRisk(riskAssessor.assess(new ClaimRiskAssessor.Input(
                coverage.coverStart(), cmd.lossDate(), today, cmd.claimedAmount(),
                coverage.coverageLimit(), claims.countByPolicyId(cmd.policyId()))));

        claim = claims.saveAndFlush(claim);
        claim.assignNumber("CLM-%06d".formatted(claim.getId()));
        return claim;
    }

    @Transactional
    public Claim approve(Long id, Money amount) {
        Claim claim = get(id);
        Money limit = policies.coverageOn(claim.policyId(), claim.lossDate()).coverageLimit();
        claim.approve(amount, limit);
        return claim;
    }

    @Transactional
    public Claim deny(Long id) {
        Claim claim = get(id);
        claim.deny();
        return claim;
    }

    @Transactional
    public Claim pay(Long id) {
        Claim claim = get(id);
        claim.pay();
        return claim;
    }

    @Transactional
    public Claim close(Long id) {
        Claim claim = get(id);
        claim.close();
        return claim;
    }

    @Transactional(readOnly = true)
    public Claim get(Long id) {
        return claims.findById(id).orElseThrow(() -> new NotFoundException("Claim", id));
    }

    @Transactional(readOnly = true)
    public List<Claim> recent() {
        return claims.findTop100ByOrderByIdDesc();
    }

    /** The adjuster's work queue: claims waiting for a decision, riskiest first. */
    @Transactional(readOnly = true)
    public List<Claim> awaitingDecision() {
        return claims.findQueue(ClaimStatus.REPORTED, Limit.of(100));
    }

    @Transactional(readOnly = true)
    public List<Claim> forPolicy(Long policyId) {
        return claims.findByPolicyIdOrderByIdDesc(policyId);
    }
}
