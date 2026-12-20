package com.palak.insurance.policy.events;

import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.money.Money;

import java.time.LocalDate;

/**
 * Published by the policy module when cover starts. Public contract between modules:
 * billing listens for it; nobody reads the policy table directly.
 */
public record PolicyIssued(Long policyId,
                           String policyNumber,
                           Money annualPremium,
                           PaymentPlan paymentPlan,
                           LocalDate effectiveDate) {
}
