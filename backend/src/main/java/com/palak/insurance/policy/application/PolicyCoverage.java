package com.palak.insurance.policy.application;

import com.palak.insurance.shared.money.Money;

import java.time.LocalDate;

/**
 * What another module (claims) may know about a policy's cover on one date.
 * A read-only answer, so claims never touches the policy entity or table.
 */
public record PolicyCoverage(Long policyId,
                             String policyNumber,
                             Money coverageLimit,
                             LocalDate coverStart,
                             LocalDate askedFor,
                             boolean covered) {
}
