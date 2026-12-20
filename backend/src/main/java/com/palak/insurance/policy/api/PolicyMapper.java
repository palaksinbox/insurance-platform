package com.palak.insurance.policy.api;

import com.palak.insurance.policy.api.dto.PolicyResponse;
import com.palak.insurance.policy.domain.CoverPeriod;
import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.policy.domain.PolicyNumber;
import com.palak.insurance.policy.domain.PolicyStatus;
import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.shared.money.Money;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Entity to DTO. One place, so the API shape can change without touching the domain. */
final class PolicyMapper {

    private PolicyMapper() {
    }

    static PolicyResponse toResponse(Policy p) {
        RiskProfile risk = p.riskProfile();
        Optional<CoverPeriod> cover = p.coverPeriod();
        PolicyResponse.Premium premium = p.premiumBreakdown()
                .map(b -> new PolicyResponse.Premium(
                        b.baseRate().amount(), b.driverFactor(), b.vehicleFactor(),
                        b.accidentFactor(), b.annualPremium().amount(),
                        b.combinedFactor(), b.riskScore(), b.riskLevel().name()))
                .orElse(null);

        return new PolicyResponse(
                p.getId(),
                p.getVersion(),
                p.policyNumber().map(PolicyNumber::value).orElse(null),
                p.holderName(),
                p.product().name(),
                p.status().name(),
                p.paymentPlan().name(),
                risk.driverAge(),
                risk.vehicleYear(),
                risk.accidentsLast3Years(),
                p.coverageLimit().amount(),
                premium,
                cover.map(CoverPeriod::start).orElse(null),
                cover.map(CoverPeriod::end).orElse(null),
                p.cancellationDate(),
                actions(p));
    }

    static PolicyResponse.Summary toSummary(Policy p) {
        return new PolicyResponse.Summary(
                p.getId(),
                p.policyNumber().map(PolicyNumber::value).orElse(null),
                p.holderName(),
                p.status().name(),
                p.premiumBreakdown().map(b -> b.annualPremium().amount()).orElse(null),
                p.coverPeriod().map(CoverPeriod::start).orElse(null));
    }

    /** Next statuses the state machine allows, as the actions a user can take. EXPIRED is automatic. */
    private static List<String> actions(Policy p) {
        return p.allowedNext().stream()
                .filter(s -> s != PolicyStatus.EXPIRED)
                .map(s -> switch (s) {
                    case QUOTED -> "QUOTE";
                    case BOUND -> "BIND";
                    case ISSUED -> "ISSUE";
                    case CANCELLED -> "CANCEL";
                    default -> s.name();
                })
                .toList();
    }

    static Money money(BigDecimal amount) {
        return new Money(amount);
    }
}
