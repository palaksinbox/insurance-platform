package com.palak.insurance.policy;

import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;
import com.palak.insurance.policy.domain.rating.AutoRatingStrategy;
import com.palak.insurance.policy.domain.rating.RatingEngine;
import com.palak.insurance.policy.domain.rating.RatingStrategy;
import com.palak.insurance.shared.domain.RiskLevel;
import com.palak.insurance.shared.money.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Year;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AutoRatingStrategyTest implements RatingStrategyContract {

    private static final Year YEAR = Year.of(2026);
    private final AutoRatingStrategy rating = new AutoRatingStrategy();

    @Override
    public RatingStrategy strategy() {
        return rating;
    }

    @ParameterizedTest(name = "age {0}, car {1}, {2} accidents -> ₹{3}")
    @CsvSource({
            "35, 2024, 0, 12000.00",   // base rate only
            "24, 2024, 0, 18000.00",   // young driver x1.50
            "25, 2024, 0, 12000.00",   // boundary: 25 is not young
            "60, 2024, 0, 12000.00",   // boundary: 60 is not senior
            "61, 2024, 0, 14400.00",   // senior driver x1.20
            "35, 2016, 0, 12000.00",   // boundary: 10-year-old car
            "35, 2015, 0, 13800.00",   // 11-year-old car x1.15
            "35, 2024, 2, 18000.00",   // two accidents x1.50
            "22, 2024, 1, 22500.00",   // young + one accident
            "22, 2010, 3, 36225.00"    // 12000 x 1.50 x 1.15 x 1.75
    })
    void premiums(int age, int vehicleYear, int accidents, String expected) {
        Money premium = rating.price(new RiskProfile(age, vehicleYear, accidents), YEAR).annualPremium();
        assertThat(premium).isEqualTo(Money.of(expected));
    }

    @ParameterizedTest(name = "age {0}, car {1}, {2} accidents -> {3} ({4}/100)")
    @CsvSource({
            "35, 2024, 0, LOW, 0",       // x1.00
            "61, 2024, 0, MEDIUM, 10",   // x1.20
            "35, 2024, 2, MEDIUM, 25",   // x1.50
            "22, 2024, 1, HIGH, 44",     // x1.875
            "22, 2010, 3, HIGH, 100"     // x3.02, capped
    })
    void pricingRiskLevel(int age, int vehicleYear, int accidents, RiskLevel level, int score) {
        var breakdown = rating.price(new RiskProfile(age, vehicleYear, accidents), YEAR);
        assertThat(breakdown.riskLevel()).isEqualTo(level);
        assertThat(breakdown.riskScore()).isEqualTo(score);
    }

    @Test
    void engineRoutesToTheStrategyForTheProduct() {
        RatingEngine engine = new RatingEngine(List.of(rating));
        assertThat(engine.price(ProductType.AUTO, new RiskProfile(35, 2024, 0), YEAR).annualPremium())
                .isEqualTo(Money.of(12_000));
    }

    @Test
    void engineRejectsDuplicateStrategies() {
        assertThatThrownBy(() -> new RatingEngine(List.of(rating, new AutoRatingStrategy())))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void engineRejectsUnknownProduct() {
        RatingEngine empty = new RatingEngine(List.of());
        assertThatThrownBy(() -> empty.price(ProductType.AUTO, new RiskProfile(35, 2024, 0), YEAR))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void riskProfileValidatesItself() {
        assertThatThrownBy(() -> new RiskProfile(17, 2020, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RiskProfile(30, 1979, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RiskProfile(30, 2020, -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
