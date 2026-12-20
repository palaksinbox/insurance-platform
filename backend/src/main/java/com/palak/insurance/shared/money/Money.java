package com.palak.insurance.shared.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable amount of Indian rupees, always held to 2 decimal places (paise).
 * All money in the system goes through this type, never through double.
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

    private static final int SCALE = 2;
    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Money cannot be negative: " + amount);
        }
        amount = amount.setScale(SCALE, RoundingMode.HALF_UP);
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public static Money of(long rupees) {
        return new Money(BigDecimal.valueOf(rupees));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(other.amount));
    }

    public Money times(BigDecimal factor) {
        return new Money(amount.multiply(factor));
    }

    public boolean isGreaterThan(Money other) {
        return compareTo(other) > 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    /**
     * Splits into {@code parts} amounts that add up to exactly this amount.
     * Every part is rounded down to the paisa; the remainder goes on the last part.
     */
    public List<Money> split(int parts) {
        if (parts < 1) {
            throw new IllegalArgumentException("parts must be at least 1");
        }
        BigDecimal each = amount.divide(BigDecimal.valueOf(parts), SCALE, RoundingMode.DOWN);
        BigDecimal last = amount.subtract(each.multiply(BigDecimal.valueOf(parts - 1L)));

        List<Money> result = new ArrayList<>(parts);
        for (int i = 1; i < parts; i++) {
            result.add(new Money(each));
        }
        result.add(new Money(last));
        return Collections.unmodifiableList(result);
    }

    public static Money sum(List<Money> amounts) {
        return amounts.stream().reduce(ZERO, Money::plus);
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return "₹" + amount.toPlainString();
    }
}
