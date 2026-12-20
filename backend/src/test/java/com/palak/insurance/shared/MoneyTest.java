package com.palak.insurance.shared;

import com.palak.insurance.shared.money.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void alwaysHoldsTwoDecimalPlaces() {
        assertThat(Money.of("10.005").amount()).isEqualByComparingTo("10.01");
        assertThat(Money.of(5).amount().scale()).isEqualTo(2);
    }

    @Test
    void cannotBeNegative() {
        assertThatThrownBy(() -> Money.of("-1")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void equalityIsByValue() {
        assertThat(Money.of("100")).isEqualTo(Money.of("100.00"));
    }

    @Test
    void splitPutsRemainderOnLastPart() {
        List<Money> parts = Money.of("100").split(3);
        assertThat(parts).containsExactly(Money.of("33.33"), Money.of("33.33"), Money.of("33.34"));
        assertThat(Money.sum(parts)).isEqualTo(Money.of("100"));
    }

    @Test
    void splitIntoOnePartReturnsTheWhole() {
        assertThat(Money.of("22500").split(1)).containsExactly(Money.of("22500"));
    }

    @Test
    void splitRejectsZeroParts() {
        assertThatThrownBy(() -> Money.of("10").split(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void comparesAndMultiplies() {
        assertThat(Money.of("10").isGreaterThan(Money.of("9.99"))).isTrue();
        assertThat(Money.of("9.99").isGreaterThan(Money.of("10"))).isFalse();
        assertThat(Money.of("12000").times(new BigDecimal("1.5"))).isEqualTo(Money.of("18000"));
        assertThat(Money.of("10").minus(Money.of("2.50"))).isEqualTo(Money.of("7.50"));
        assertThat(Money.ZERO.isZero()).isTrue();
    }
}
