package com.palak.insurance.billing;

import com.palak.insurance.billing.domain.Invoice;
import com.palak.insurance.billing.domain.InvoiceStatus;
import com.palak.insurance.shared.domain.PaymentPlan;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.money.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvoiceTest {

    private final LocalDate start = LocalDate.of(2026, 12, 1);

    @Test
    void monthlyPlanOf22500MakesTwelveInvoicesOf1875() {
        List<Invoice> invoices = Invoice.schedule(7L, PaymentPlan.MONTHLY.split(Money.of(22_500)), start);

        assertThat(invoices).hasSize(12)
                .allMatch(i -> i.amount().equals(Money.of(1_875)))
                .allMatch(i -> i.status() == InvoiceStatus.DUE)
                .allMatch(i -> i.policyId() == 7L);
        assertThat(invoices.getLast().dueDate()).isEqualTo(LocalDate.of(2027, 11, 1));
    }

    @Test
    void annualPlanMakesOneInvoiceDueOnCoverStart() {
        List<Invoice> invoices = Invoice.schedule(7L, PaymentPlan.ANNUAL.split(Money.of(13_800)), start);

        assertThat(invoices).singleElement()
                .satisfies(i -> {
                    assertThat(i.amount()).isEqualTo(Money.of(13_800));
                    assertThat(i.dueDate()).isEqualTo(start);
                });
    }

    @Test
    void payingMarksPaidAndRecordsTheDate() {
        Invoice invoice = Invoice.schedule(1L, List.of(Money.of(100)), start).getFirst();
        invoice.pay(start.plusDays(3));

        assertThat(invoice.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.paidOn()).isEqualTo(start.plusDays(3));
    }

    @Test
    void cannotPayTwice() {
        Invoice invoice = Invoice.schedule(1L, List.of(Money.of(100)), start).getFirst();
        invoice.pay(start);

        assertThatThrownBy(() -> invoice.pay(start)).isInstanceOf(InvalidTransitionException.class);
    }
}
