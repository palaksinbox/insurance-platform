package com.palak.insurance.claims.domain;

import com.palak.insurance.shared.domain.RiskLevel;
import com.palak.insurance.shared.money.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Rule-based triage score for a new claim (0–100). Transparent on purpose:
 * every point comes from a named signal the adjuster can see. It advises; it never approves or denies.
 *
 * Signals (classic claims-handling red flags):
 *   - early claim:     loss soon after cover started
 *   - large claim:     claimed amount is a big share of the coverage limit
 *   - late report:     long gap between the loss and reporting it
 *   - frequent claims: the policy already has other claims
 *
 * Score 0–29 = LOW, 30–59 = MEDIUM, 60–100 = HIGH.
 * Fast-track eligible = LOW risk and claimed amount up to ₹10,000.
 */
public class ClaimRiskAssessor {

    static final int MEDIUM_FROM = 30;
    static final int HIGH_FROM = 60;
    static final Money FAST_TRACK_MAX = Money.of(10_000);

    /** Everything the assessor needs, gathered by the service at first notice of loss. */
    public record Input(LocalDate coverStart,
                        LocalDate lossDate,
                        LocalDate reportedOn,
                        Money claimedAmount,
                        Money coverageLimit,
                        long priorClaimsOnPolicy) {

        public Input {
            Objects.requireNonNull(coverStart, "coverStart");
            Objects.requireNonNull(lossDate, "lossDate");
            Objects.requireNonNull(reportedOn, "reportedOn");
            Objects.requireNonNull(claimedAmount, "claimedAmount");
            Objects.requireNonNull(coverageLimit, "coverageLimit");
        }
    }

    /** One reason that added points, shown to the adjuster as-is. */
    public record Factor(String label, int points) {
    }

    public record Assessment(int score, RiskLevel level, List<Factor> factors, boolean fastTrackEligible) {

        public Assessment {
            factors = List.copyOf(factors);
        }
    }

    public Assessment assess(Input in) {
        List<Factor> factors = new ArrayList<>();

        long daysIntoCover = ChronoUnit.DAYS.between(in.coverStart(), in.lossDate());
        if (daysIntoCover < 30) {
            factors.add(new Factor("Loss within 30 days of cover starting (day " + daysIntoCover + ")", 30));
        } else if (daysIntoCover < 90) {
            factors.add(new Factor("Loss within 90 days of cover starting (day " + daysIntoCover + ")", 15));
        }

        // compare exactly (claimed x 100 vs limit x threshold) so rounding never moves a claim across a band
        BigDecimal claimedTimes100 = in.claimedAmount().amount().multiply(BigDecimal.valueOf(100));
        BigDecimal limit = in.coverageLimit().amount();
        int percent = claimedTimes100.divide(limit, 0, RoundingMode.HALF_UP).intValue();
        if (claimedTimes100.compareTo(limit.multiply(BigDecimal.valueOf(50))) >= 0) {
            factors.add(new Factor("Claim is " + percent + "% of the coverage limit", 30));
        } else if (claimedTimes100.compareTo(limit.multiply(BigDecimal.valueOf(20))) >= 0) {
            factors.add(new Factor("Claim is " + percent + "% of the coverage limit", 15));
        }

        long reportDelay = ChronoUnit.DAYS.between(in.lossDate(), in.reportedOn());
        if (reportDelay > 30) {
            factors.add(new Factor("Reported " + reportDelay + " days after the loss", 20));
        } else if (reportDelay > 7) {
            factors.add(new Factor("Reported " + reportDelay + " days after the loss", 10));
        }

        if (in.priorClaimsOnPolicy() >= 2) {
            factors.add(new Factor(in.priorClaimsOnPolicy() + " earlier claims on this policy", 20));
        } else if (in.priorClaimsOnPolicy() == 1) {
            factors.add(new Factor("1 earlier claim on this policy", 10));
        }

        int score = Math.min(100, factors.stream().mapToInt(Factor::points).sum());
        RiskLevel level = levelFor(score);
        boolean fastTrack = level == RiskLevel.LOW && !in.claimedAmount().isGreaterThan(FAST_TRACK_MAX);
        return new Assessment(score, level, factors, fastTrack);
    }

    public static RiskLevel levelFor(int score) {
        if (score >= HIGH_FROM) return RiskLevel.HIGH;
        if (score >= MEDIUM_FROM) return RiskLevel.MEDIUM;
        return RiskLevel.LOW;
    }
}
