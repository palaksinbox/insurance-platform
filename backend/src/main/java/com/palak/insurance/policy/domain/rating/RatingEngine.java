package com.palak.insurance.policy.domain.rating;

import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;

import java.time.Year;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Picks the right strategy for a product at runtime (polymorphism, no if/else on product). */
public class RatingEngine {

    private final Map<ProductType, RatingStrategy> strategies = new EnumMap<>(ProductType.class);

    public RatingEngine(List<RatingStrategy> strategies) {
        for (RatingStrategy s : strategies) {
            if (this.strategies.put(s.product(), s) != null) {
                throw new IllegalStateException("Two rating strategies for " + s.product());
            }
        }
    }

    public PremiumBreakdown price(ProductType product, RiskProfile risk, Year currentYear) {
        RatingStrategy strategy = strategies.get(product);
        if (strategy == null) {
            throw new IllegalArgumentException("No rating strategy for product " + product);
        }
        return strategy.price(risk, currentYear);
    }
}
