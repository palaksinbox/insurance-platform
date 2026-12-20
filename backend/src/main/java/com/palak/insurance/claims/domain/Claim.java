package com.palak.insurance.claims.domain;

import com.palak.insurance.shared.domain.BaseEntity;
import com.palak.insurance.shared.domain.RiskLevel;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.error.LimitExceededException;
import com.palak.insurance.shared.error.NotCoveredException;
import com.palak.insurance.shared.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A loss reported against a policy. Owns the claim rules:
 * cover on the date of loss, approve no more than claimed or the coverage limit,
 * and the status flow in {@link ClaimStatus}.
 */
@Entity
@Table(name = "claim")
public class Claim extends BaseEntity {

    private static final String REASON_SEPARATOR = "\n";
    private static final String REASON_POINTS = " ::+";

    @Column(name = "claim_number")
    private String claimNumber;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "policy_number")
    private String policyNumber;

    @Column(name = "loss_date", nullable = false)
    private LocalDate lossDate;

    @Column(name = "reported_on", nullable = false)
    private LocalDate reportedOn;

    @Column(nullable = false)
    private String description;

    @Column(name = "claimed_amount", nullable = false)
    private BigDecimal claimedAmount;

    @Column(name = "approved_amount")
    private BigDecimal approvedAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClaimStatus status = ClaimStatus.REPORTED;

    // triage snapshot taken at first notice of loss (null for claims loaded without assessment)
    @Column(name = "risk_score")
    private Integer riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level")
    private RiskLevel riskLevel;

    @Column(name = "risk_reasons")
    private String riskReasons;

    protected Claim() {
    }

    /**
     * First notice of loss. Rejected if the loss is in the future or the policy
     * did not cover the date of loss (a policy cancelled later still covers earlier losses).
     */
    public static Claim report(Long policyId, String policyNumber, LocalDate lossDate, LocalDate today,
                               String description, Money claimedAmount, boolean policyCoveredLossDate) {
        Objects.requireNonNull(policyId, "policyId");
        Objects.requireNonNull(lossDate, "lossDate");
        if (lossDate.isAfter(today)) {
            throw new NotCoveredException("Loss date " + lossDate + " is in the future");
        }
        if (!policyCoveredLossDate) {
            throw new NotCoveredException("Policy " + (policyNumber == null ? policyId : policyNumber)
                    + " was not in force on " + lossDate);
        }
        if (claimedAmount.isZero()) {
            throw new IllegalArgumentException("Claimed amount must be positive");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description is required");
        }
        Claim claim = new Claim();
        claim.policyId = policyId;
        claim.policyNumber = policyNumber;
        claim.lossDate = lossDate;
        claim.reportedOn = today;
        claim.description = description.strip();
        claim.claimedAmount = claimedAmount.amount();
        return claim;
    }

    /** Stores the triage result once, when the claim is reported. Advisory only: it changes no status. */
    public void recordRisk(ClaimRiskAssessor.Assessment assessment) {
        if (riskScore != null) {
            throw new IllegalStateException("Risk already assessed");
        }
        this.riskScore = assessment.score();
        this.riskLevel = assessment.level();
        this.riskReasons = assessment.factors().stream()
                .map(f -> f.label() + REASON_POINTS + f.points())
                .collect(Collectors.joining(REASON_SEPARATOR));
    }

    /** The stored triage result, rebuilt for display; empty if the claim was never assessed. */
    public Optional<ClaimRiskAssessor.Assessment> riskAssessment() {
        if (riskScore == null) {
            return Optional.empty();
        }
        List<ClaimRiskAssessor.Factor> factors = (riskReasons == null || riskReasons.isEmpty())
                ? List.of()
                : Arrays.stream(riskReasons.split(REASON_SEPARATOR))
                    .map(r -> {
                        int at = r.lastIndexOf(REASON_POINTS);
                        return new ClaimRiskAssessor.Factor(r.substring(0, at),
                                Integer.parseInt(r.substring(at + REASON_POINTS.length())));
                    })
                    .toList();
        boolean fastTrack = riskLevel == RiskLevel.LOW
                && !claimedAmount().isGreaterThan(ClaimRiskAssessor.FAST_TRACK_MAX);
        return Optional.of(new ClaimRiskAssessor.Assessment(riskScore, riskLevel, factors, fastTrack));
    }

    /** Assigned once, after the claim has an id. */
    public void assignNumber(String number) {
        if (claimNumber != null) {
            throw new IllegalStateException("Claim number already assigned");
        }
        this.claimNumber = number;
    }

    public void approve(Money amount, Money coverageLimit) {
        if (amount.isZero()) {
            throw new IllegalArgumentException("Approved amount must be positive");
        }
        if (amount.isGreaterThan(claimedAmount())) {
            throw new LimitExceededException("Cannot approve " + amount + ": only " + claimedAmount() + " was claimed");
        }
        if (amount.isGreaterThan(coverageLimit)) {
            throw new LimitExceededException("Cannot approve " + amount + ": coverage limit is " + coverageLimit);
        }
        moveTo(ClaimStatus.APPROVED);
        this.approvedAmount = amount.amount();
    }

    public void deny() {
        moveTo(ClaimStatus.DENIED);
    }

    public void pay() {
        moveTo(ClaimStatus.PAID);
    }

    public void close() {
        moveTo(ClaimStatus.CLOSED);
    }

    public Set<ClaimStatus> allowedNext() {
        return status.allowedNext();
    }

    private void moveTo(ClaimStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidTransitionException("Claim", status, next);
        }
        status = next;
    }

    public String claimNumber() { return claimNumber; }
    public Long policyId() { return policyId; }
    public String policyNumber() { return policyNumber; }
    public LocalDate lossDate() { return lossDate; }
    public LocalDate reportedOn() { return reportedOn; }
    public String description() { return description; }
    public Money claimedAmount() { return new Money(claimedAmount); }
    public Optional<Money> approvedAmount() { return Optional.ofNullable(approvedAmount).map(Money::new); }
    public ClaimStatus status() { return status; }
}
