package com.palak.insurance.policy;

import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.policy.domain.rating.PremiumBreakdown;
import com.palak.insurance.policy.domain.rating.RatingStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Liskov substitution in practice: every RatingStrategy must honour these rules.
 * A new product's strategy gets every check by implementing {@link #strategy()}.
 * The input space is small, so it is checked exhaustively: every age, vehicle year and accident count.
 */
interface RatingStrategyContract {

    Year YEAR = Year.of(2026);

    RatingStrategy strategy();

    @Test
    default void everyRiskGetsAPositivePremiumEqualToBaseTimesFactors() {
        int checked = 0;
        for (int age = 18; age <= 100; age++) {
            for (int vehicleYear = 1980; vehicleYear <= 2026; vehicleYear++) {
                for (int accidents = 0; accidents <= 10; accidents++) {
                    PremiumBreakdown b = strategy().price(new RiskProfile(age, vehicleYear, accidents), YEAR);
                    BigDecimal expected = b.baseRate().amount()
                            .multiply(b.driverFactor()).multiply(b.vehicleFactor()).multiply(b.accidentFactor())
                            .setScale(2, RoundingMode.HALF_UP);

                    assertThat(b.annualPremium().amount()).isPositive();
                    assertThat(b.annualPremium().amount()).isEqualByComparingTo(expected);
                    checked++;
                }
            }
        }
        assertThat(checked).isEqualTo(83 * 47 * 11);
    }

    @Test
    default void moreAccidentsNeverMeansCheaper() {
        for (int age = 18; age <= 100; age++) {
            for (int accidents = 0; accidents < 10; accidents++) {
                var fewer = strategy().price(new RiskProfile(age, 2020, accidents), YEAR).annualPremium();
                var more = strategy().price(new RiskProfile(age, 2020, accidents + 1), YEAR).annualPremium();
                assertThat(more).isGreaterThan(fewer);
            }
        }
    }
}
