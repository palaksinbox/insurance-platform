package com.palak.insurance.policy.domain.rating;

import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;

import java.time.Year;

/**
 * Prices one product. Every implementation must return a positive premium
 * with a breakdown whose factors multiply out to that premium
 * (checked for all implementations by RatingStrategyContract).
 */
public interface RatingStrategy {

    ProductType product();

    PremiumBreakdown price(RiskProfile risk, Year currentYear);
}
