package com.palak.insurance.policy.domain.rating;

import com.palak.insurance.shared.domain.RiskLevel;
import com.palak.insurance.shared.money.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** The price and why: base rate times each risk factor. Shown to the customer as-is. */
public record PremiumBreakdown(Money baseRate,
                               BigDecimal driverFactor,
                               BigDecimal vehicleFactor,
                               BigDecimal accidentFactor,
                               Money annualPremium) {

    public PremiumBreakdown {
        Objects.requireNonNull(baseRate);
        Objects.requireNonNull(driverFactor);
        Objects.requireNonNull(vehicleFactor);
        Objects.requireNonNull(accidentFactor);
        Objects.requireNonNull(annualPremium);
        if (annualPremium.isZero()) {
            throw new IllegalArgumentException("Premium must be positive");
        }
    }

    /** All risk factors multiplied: 1.00 = the cheapest possible risk. */
    public BigDecimal combinedFactor() {
        return driverFactor.multiply(vehicleFactor).multiply(accidentFactor).setScale(4, RoundingMode.HALF_UP);
    }

    /** 0–100 pricing-risk score: 0 at factor 1.00, 100 at factor 3.00 or more. */
    public int riskScore() {
        BigDecimal above = combinedFactor().subtract(BigDecimal.ONE).multiply(BigDecimal.valueOf(50));
        return Math.max(0, Math.min(100, above.setScale(0, RoundingMode.HALF_UP).intValue()));
    }

    /** Under ×1.20 = LOW, under ×1.80 = MEDIUM, otherwise HIGH. */
    public RiskLevel riskLevel() {
        BigDecimal f = combinedFactor();
        if (f.compareTo(new BigDecimal("1.20")) < 0) return RiskLevel.LOW;
        if (f.compareTo(new BigDecimal("1.80")) < 0) return RiskLevel.MEDIUM;
        return RiskLevel.HIGH;
    }

    public static PremiumBreakdown of(Money baseRate, BigDecimal driverFactor,
                                      BigDecimal vehicleFactor, BigDecimal accidentFactor) {
        // multiply the factors first so the premium is rounded once, not at every step
        BigDecimal combined = driverFactor.multiply(vehicleFactor).multiply(accidentFactor);
        Money premium = baseRate.times(combined);
        return new PremiumBreakdown(baseRate, driverFactor, vehicleFactor, accidentFactor, premium);
    }
}
