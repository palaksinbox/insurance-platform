package com.palak.insurance.billing;

import com.palak.insurance.billing.domain.Invoice;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.money.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Outcome metric #2: zero rupee billing discrepancies.
 * Property-style test: 100,000 random premiums (fixed seed, so failures are reproducible),
 * each split by every payment plan. Every split must add up to exactly the premium.
 */
class InstallmentPropertiesTest {

    private static final int CASES = 100_000;
    private static final long SEED = 20261220L;

    /** Random amount between ₹0.01 and ₹99,99,999.99, in whole paise. */
    private static Money randomPremium(Random random) {
        long paise = 1 + (long) (random.nextDouble() * 999_999_999L);
        return new Money(BigDecimal.valueOf(paise, 2));
    }

    @Test
    void invoicesAlwaysAddUpToThePremium() {
        Random random = new Random(SEED);
        int discrepancies = 0;

        for (int i = 0; i < CASES; i++) {
            Money premium = randomPremium(random);
            for (PaymentPlan plan : PaymentPlan.values()) {
                List<Invoice> invoices = Invoice.schedule(1L, plan.split(premium), LocalDate.of(2026, 1, 31));
                Money total = Money.sum(invoices.stream().map(Invoice::amount).toList());
                if (!total.equals(premium) || invoices.size() != plan.installments()) {
                    discrepancies++;
                }
            }
        }

        System.out.printf("Billing property check: %,d premiums x %d plans, %d discrepancies%n",
                CASES, PaymentPlan.values().length, discrepancies);
        assertThat(discrepancies).isZero();
    }

    @Test
    void installmentsAreEqualExceptTheLastWhichCarriesTheRemainder() {
        Random random = new Random(SEED + 1);

        for (int i = 0; i < CASES; i++) {
            Money premium = randomPremium(random);
            for (PaymentPlan plan : PaymentPlan.values()) {
                List<Money> parts = plan.split(premium);
                Money first = parts.getFirst();
                BigDecimal extra = parts.getLast().amount().subtract(first.amount());
                BigDecimal maxExtra = new BigDecimal("0.01").multiply(BigDecimal.valueOf(plan.installments() - 1L));

                assertThat(parts.subList(0, parts.size() - 1)).allMatch(p -> p.equals(first));
                assertThat(extra).isBetween(BigDecimal.ZERO, maxExtra);
            }
        }
    }

    @Test
    void edgeAmountsSplitExactly() {
        for (String amount : List.of("0.01", "0.11", "1.00", "11.99", "100.00", "22500.00", "99999999.99")) {
            Money premium = Money.of(amount);
            for (PaymentPlan plan : PaymentPlan.values()) {
                assertThat(Money.sum(plan.split(premium))).as(amount + " " + plan).isEqualTo(premium);
            }
        }
    }

    @Test
    void dueDatesAreOneMonthApartFromCoverStart() {
        LocalDate start = LocalDate.of(2026, 1, 31);
        List<Invoice> invoices = Invoice.schedule(1L, PaymentPlan.MONTHLY.split(Money.of(22_500)), start);

        for (int i = 0; i < invoices.size(); i++) {
            assertThat(invoices.get(i).installmentNo()).isEqualTo(i + 1);
            assertThat(invoices.get(i).dueDate()).isEqualTo(start.plusMonths(i));
        }
    }
}
