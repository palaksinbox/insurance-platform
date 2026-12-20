package com.palak.insurance.policy.domain;

import com.palak.insurance.policy.domain.rating.PremiumBreakdown;
import com.palak.insurance.policy.events.PolicyIssued;
import com.palak.insurance.shared.domain.BaseEntity;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.error.BusinessRuleException;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.error.StaleVersionException;
import com.palak.insurance.shared.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * An auto insurance policy. Rich domain object: it owns its rules.
 * No setters; state changes only through the lifecycle methods below,
 * each of which goes through the {@link PolicyStatus} state machine.
 */
@Entity
@Table(name = "policy")
public class Policy extends BaseEntity {

    @Column(name = "policy_number")
    private String policyNumber;

    @Column(name = "holder_name", nullable = false)
    private String holderName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductType product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PolicyStatus status = PolicyStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_plan", nullable = false)
    private PaymentPlan paymentPlan;

    @Column(name = "driver_age", nullable = false)
    private int driverAge;

    @Column(name = "vehicle_year", nullable = false)
    private int vehicleYear;

    @Column(nullable = false)
    private int accidents;

    @Column(name = "coverage_limit", nullable = false)
    private BigDecimal coverageLimit;

    @Column(name = "base_rate")
    private BigDecimal baseRate;
    @Column(name = "driver_factor")
    private BigDecimal driverFactor;
    @Column(name = "vehicle_factor")
    private BigDecimal vehicleFactor;
    @Column(name = "accident_factor")
    private BigDecimal accidentFactor;
    @Column(name = "annual_premium")
    private BigDecimal annualPremium;

    @Column(name = "effective_date")
    private LocalDate effectiveDate;
    @Column(name = "expiry_date")
    private LocalDate expiryDate;
    @Column(name = "cancellation_date")
    private LocalDate cancellationDate;

    protected Policy() {
        // for JPA
    }

    private Policy(String holderName, ProductType product, RiskProfile risk, Money coverageLimit, PaymentPlan plan) {
        changeHolderName(holderName);
        this.product = Objects.requireNonNull(product, "product");
        this.paymentPlan = Objects.requireNonNull(plan, "paymentPlan");
        this.driverAge = risk.driverAge();
        this.vehicleYear = risk.vehicleYear();
        this.accidents = risk.accidentsLast3Years();
        if (coverageLimit.isZero()) {
            throw new IllegalArgumentException("Coverage limit must be positive");
        }
        this.coverageLimit = coverageLimit.amount();
    }

    /** Step 1: the customer's details. */
    public static Policy submit(String holderName, ProductType product, RiskProfile risk,
                                Money coverageLimit, PaymentPlan plan) {
        return new Policy(holderName, product, risk, coverageLimit, plan);
    }

    /** Step 2: price the risk. Can be repeated while QUOTED. */
    public void quote(PremiumBreakdown breakdown) {
        moveTo(PolicyStatus.QUOTED);
        this.baseRate = breakdown.baseRate().amount();
        this.driverFactor = breakdown.driverFactor();
        this.vehicleFactor = breakdown.vehicleFactor();
        this.accidentFactor = breakdown.accidentFactor();
        this.annualPremium = breakdown.annualPremium().amount();
    }

    /** Step 3: the customer accepts the price. */
    public void bind() {
        moveTo(PolicyStatus.BOUND);
    }

    /** Step 4: cover starts. Returns the event other modules react to. */
    public PolicyIssued issue(LocalDate effective, PolicyNumber number) {
        Objects.requireNonNull(effective, "effectiveDate");
        Objects.requireNonNull(number, "policyNumber");
        moveTo(PolicyStatus.ISSUED);
        CoverPeriod cover = CoverPeriod.oneYearFrom(effective);
        this.effectiveDate = cover.start();
        this.expiryDate = cover.end();
        this.policyNumber = number.value();
        return new PolicyIssued(getId(), policyNumber, annualPremium(), paymentPlan, effectiveDate);
    }

    /** Ends cover from {@code onDate}. Losses before that date stay covered. */
    public void cancel(LocalDate onDate) {
        Objects.requireNonNull(onDate, "cancellationDate");
        if (effectiveDate != null && onDate.isBefore(effectiveDate)) {
            throw new BusinessRuleException("Cancellation date cannot be before cover starts (" + effectiveDate + ")");
        }
        moveTo(PolicyStatus.CANCELLED);
        this.cancellationDate = onDate;
    }

    /** An edit made from a copy loaded at {@code expectedVersion}; rejected if the copy is stale. */
    public void rename(String newHolderName, long expectedVersion) {
        if (status.isTerminal()) {
            throw new BusinessRuleException("A " + status + " policy cannot be edited");
        }
        if (!Objects.equals(getVersion(), expectedVersion)) {
            throw new StaleVersionException("Policy", expectedVersion, getVersion());
        }
        changeHolderName(newHolderName);
    }

    /** The dates this policy protects, if it was ever issued. */
    public Optional<CoverPeriod> coverPeriod() {
        if (effectiveDate == null) {
            return Optional.empty();
        }
        CoverPeriod cover = new CoverPeriod(effectiveDate, expiryDate);
        return Optional.of(cancellationDate == null ? cover : cover.endingNoLaterThan(cancellationDate));
    }

    /** Judged on the date of loss, not on today's status. */
    public boolean covers(LocalDate lossDate) {
        return coverPeriod().map(p -> p.covers(lossDate)).orElse(false);
    }

    public Set<PolicyStatus> allowedNext() {
        return status.allowedNext();
    }

    private void moveTo(PolicyStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidTransitionException("Policy", status, next);
        }
        status = next;
    }

    private void changeHolderName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Holder name is required");
        }
        this.holderName = name.strip();
    }

    // ---- read-only accessors ----

    public Optional<PolicyNumber> policyNumber() {
        return Optional.ofNullable(policyNumber).map(PolicyNumber::new);
    }

    public String holderName() { return holderName; }
    public ProductType product() { return product; }
    public PolicyStatus status() { return status; }
    public PaymentPlan paymentPlan() { return paymentPlan; }
    public RiskProfile riskProfile() { return new RiskProfile(driverAge, vehicleYear, accidents); }
    public Money coverageLimit() { return new Money(coverageLimit); }
    public LocalDate cancellationDate() { return cancellationDate; }

    public Optional<PremiumBreakdown> premiumBreakdown() {
        if (annualPremium == null) {
            return Optional.empty();
        }
        return Optional.of(new PremiumBreakdown(new Money(baseRate), driverFactor, vehicleFactor,
                accidentFactor, new Money(annualPremium)));
    }

    public Money annualPremium() {
        return premiumBreakdown().map(PremiumBreakdown::annualPremium)
                .orElseThrow(() -> new BusinessRuleException("Policy has not been quoted"));
    }
}
