package com.palak.insurance.policy.application;

import com.palak.insurance.policy.domain.rating.AutoRatingStrategy;
import com.palak.insurance.policy.domain.rating.RatingEngine;
import com.palak.insurance.policy.domain.rating.RatingStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** Wires the framework-free rating classes into Spring. Add a product = add one @Bean. */
@Configuration
class PolicyConfig {

    @Bean
    RatingStrategy autoRatingStrategy() {
        return new AutoRatingStrategy();
    }

    @Bean
    RatingEngine ratingEngine(List<RatingStrategy> strategies) {
        return new RatingEngine(strategies);
    }
}
