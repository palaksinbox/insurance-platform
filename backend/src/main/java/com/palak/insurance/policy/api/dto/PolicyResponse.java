package com.palak.insurance.policy.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What the UI sees. Never the entity itself.
 * {@code allowedActions} comes from the state machine, so the UI shows only valid buttons.
 */
public record PolicyResponse(
        Long id,
        Long version,
        String policyNumber,
        String holderName,
        String product,
        String status,
        String paymentPlan,
        int driverAge,
        int vehicleYear,
        int accidentsLast3Years,
        BigDecimal coverageLimit,
        Premium premium,
        LocalDate coverStart,
        LocalDate coverEnd,
        LocalDate cancellationDate,
        List<String> allowedActions) {

    public record Premium(BigDecimal baseRate,
                          BigDecimal driverFactor,
                          BigDecimal vehicleFactor,
                          BigDecimal accidentFactor,
                          BigDecimal annualPremium,
                          BigDecimal combinedFactor,
                          int riskScore,
                          String riskLevel) {
    }

    public record Summary(Long id,
                          String policyNumber,
                          String holderName,
                          String status,
                          BigDecimal annualPremium,
                          LocalDate coverStart) {
    }
}
