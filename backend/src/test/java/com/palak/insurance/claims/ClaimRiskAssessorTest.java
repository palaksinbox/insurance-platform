package com.palak.insurance.claims;

import com.palak.insurance.claims.domain.Claim;
import com.palak.insurance.claims.domain.ClaimRiskAssessor;
import com.palak.insurance.claims.domain.ClaimRiskAssessor.Assessment;
import com.palak.insurance.claims.domain.ClaimRiskAssessor.Input;
import com.palak.insurance.shared.domain.RiskLevel;
import com.palak.insurance.shared.money.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaimRiskAssessorTest {

    private static final LocalDate COVER_START = LocalDate.of(2026, 1, 1);
    private static final Money LIMIT = Money.of(300_000);
    private final ClaimRiskAssessor assessor = new ClaimRiskAssessor();

    /** A claim with no red flags: 200 days into cover, reported same day, 1% of limit, first claim. */
    private Input clean() {
        LocalDate loss = COVER_START.plusDays(200);
        return new Input(COVER_START, loss, loss, Money.of(3_000), LIMIT, 0);
    }

    @Test
    void cleanSmallClaimIsLowRiskAndFastTrackEligible() {
        Assessment a = assessor.assess(clean());

        assertThat(a.score()).isZero();
        assertThat(a.level()).isEqualTo(RiskLevel.LOW);
        assertThat(a.factors()).isEmpty();
        assertThat(a.fastTrackEligible()).isTrue();
    }

    @Test
    void lowRiskButAboveTenThousandIsNotFastTrack() {
        LocalDate loss = COVER_START.plusDays(200);
        Assessment a = assessor.assess(new Input(COVER_START, loss, loss, Money.of("10000.01"), LIMIT, 0));

        assertThat(a.level()).isEqualTo(RiskLevel.LOW);
        assertThat(a.fastTrackEligible()).isFalse();
    }

    @ParameterizedTest(name = "loss on day {0} of cover -> +{1}")
    @CsvSource({"0, 30", "29, 30", "30, 15", "89, 15", "90, 0"})
    void earlyClaimSignal(int day, int points) {
        LocalDate loss = COVER_START.plusDays(day);
        Assessment a = assessor.assess(new Input(COVER_START, loss, loss, Money.of(1_000), LIMIT, 0));
        assertThat(a.score()).isEqualTo(points);
    }

    @ParameterizedTest(name = "₹{0} of ₹3,00,000 -> +{1}")
    @CsvSource({"59999, 0", "60000, 15", "149999, 15", "150000, 30"})
    void largeClaimSignal(long claimed, int points) {
        LocalDate loss = COVER_START.plusDays(200);
        Assessment a = assessor.assess(new Input(COVER_START, loss, loss, Money.of(claimed), LIMIT, 0));
        assertThat(a.score()).isEqualTo(points);
    }

    @ParameterizedTest(name = "reported {0} days late -> +{1}")
    @CsvSource({"7, 0", "8, 10", "30, 10", "31, 20"})
    void lateReportSignal(int delay, int points) {
        LocalDate loss = COVER_START.plusDays(200);
        Assessment a = assessor.assess(new Input(COVER_START, loss, loss.plusDays(delay), Money.of(1_000), LIMIT, 0));
        assertThat(a.score()).isEqualTo(points);
    }

    @ParameterizedTest(name = "{0} earlier claims -> +{1}")
    @CsvSource({"0, 0", "1, 10", "2, 20", "5, 20"})
    void frequencySignal(long prior, int points) {
        LocalDate loss = COVER_START.plusDays(200);
        Assessment a = assessor.assess(new Input(COVER_START, loss, loss, Money.of(1_000), LIMIT, prior));
        assertThat(a.score()).isEqualTo(points);
    }

    @Test
    void everyRedFlagAddsUpToHighRiskCappedAt100() {
        LocalDate loss = COVER_START.plusDays(3);
        Assessment a = assessor.assess(new Input(COVER_START, loss, loss.plusDays(40), Money.of(200_000), LIMIT, 3));

        assertThat(a.score()).isEqualTo(100);            // 30 + 30 + 20 + 20
        assertThat(a.level()).isEqualTo(RiskLevel.HIGH);
        assertThat(a.factors()).hasSize(4);
        assertThat(a.fastTrackEligible()).isFalse();
    }

    @ParameterizedTest(name = "score {0} -> {1}")
    @CsvSource({"0, LOW", "29, LOW", "30, MEDIUM", "59, MEDIUM", "60, HIGH", "100, HIGH"})
    void levelBands(int score, RiskLevel level) {
        assertThat(ClaimRiskAssessor.levelFor(score)).isEqualTo(level);
    }

    @Test
    void assessmentIsStoredOnTheClaimAndReadBackIntact() {
        LocalDate loss = COVER_START.plusDays(10);
        Claim claim = Claim.report(1L, "POL-000001", loss, loss.plusDays(12), "Dent", Money.of(70_000), true);
        Assessment a = assessor.assess(new Input(COVER_START, loss, loss.plusDays(12), Money.of(70_000), LIMIT, 1));

        claim.recordRisk(a);

        assertThat(claim.riskAssessment()).hasValueSatisfying(stored -> {
            assertThat(stored.score()).isEqualTo(a.score());
            assertThat(stored.level()).isEqualTo(a.level());
            assertThat(stored.factors()).containsExactlyElementsOf(a.factors());
        });
        assertThatThrownBy(() -> claim.recordRisk(a)).isInstanceOf(IllegalStateException.class);
    }
}
