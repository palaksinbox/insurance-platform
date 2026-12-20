package com.palak.insurance.policy.domain.rating;

import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.shared.money.Money;

import java.math.BigDecimal;
import java.time.Year;

/**
 * Auto premium = ₹12,000 × driver-age factor × vehicle-age factor × accident factor.
 * Riskier driver or older car means a higher factor and a higher premium.
 */
public class AutoRatingStrategy implements RatingStrategy {

    static final Money BASE_RATE = Money.of(12_000);
    static final BigDecimal YOUNG_DRIVER = new BigDecimal("1.50");
    static final BigDecimal SENIOR_DRIVER = new BigDecimal("1.20");
    static final BigDecimal OLD_VEHICLE = new BigDecimal("1.15");
    static final BigDecimal PER_ACCIDENT = new BigDecimal("0.25");

    @Override
    public ProductType product() {
        return ProductType.AUTO;
    }

    @Override
    public PremiumBreakdown price(RiskProfile risk, Year currentYear) {
        return PremiumBreakdown.of(
                BASE_RATE,
                driverAgeFactor(risk.driverAge()),
                vehicleAgeFactor(risk.vehicleAgeIn(currentYear)),
                accidentFactor(risk.accidentsLast3Years()));
    }

    BigDecimal driverAgeFactor(int age) {
        if (age < 25) return YOUNG_DRIVER;
        if (age > 60) return SENIOR_DRIVER;
        return BigDecimal.ONE.setScale(2);
    }

    BigDecimal vehicleAgeFactor(int vehicleAge) {
        return vehicleAge > 10 ? OLD_VEHICLE : BigDecimal.ONE.setScale(2);
    }

    BigDecimal accidentFactor(int accidents) {
        return BigDecimal.ONE.add(PER_ACCIDENT.multiply(BigDecimal.valueOf(accidents)));
    }
}
