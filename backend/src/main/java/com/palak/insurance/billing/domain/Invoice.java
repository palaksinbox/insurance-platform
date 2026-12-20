package com.palak.insurance.billing.domain;

import com.palak.insurance.shared.domain.BaseEntity;
import com.palak.insurance.shared.error.InvalidTransitionException;
import com.palak.insurance.shared.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** One installment owed for a policy. Refers to the policy by id only: modules stay separate. */
@Entity
@Table(name = "invoice",
        uniqueConstraints = @UniqueConstraint(name = "uq_invoice_policy_installment",
                columnNames = {"policy_id", "installment_no"}))
public class Invoice extends BaseEntity {

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "installment_no", nullable = false)
    private int installmentNo;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status = InvoiceStatus.DUE;

    @Column(name = "paid_on")
    private LocalDate paidOn;

    protected Invoice() {
    }

    private Invoice(Long policyId, int installmentNo, Money amount, LocalDate dueDate) {
        this.policyId = Objects.requireNonNull(policyId);
        this.installmentNo = installmentNo;
        this.amount = amount.amount();
        this.dueDate = Objects.requireNonNull(dueDate);
    }

    /**
     * One invoice per installment, one month apart from the cover start.
     * The amounts always add up to exactly {@code installments} total.
     */
    public static List<Invoice> schedule(Long policyId, List<Money> installments, LocalDate firstDueDate) {
        List<Invoice> invoices = new ArrayList<>(installments.size());
        for (int i = 0; i < installments.size(); i++) {
            invoices.add(new Invoice(policyId, i + 1, installments.get(i), firstDueDate.plusMonths(i)));
        }
        return invoices;
    }

    public void pay(LocalDate on) {
        if (!status.canMoveTo(InvoiceStatus.PAID)) {
            throw new InvalidTransitionException("Invoice", status, InvoiceStatus.PAID);
        }
        status = InvoiceStatus.PAID;
        paidOn = on;
    }

    public Long policyId() { return policyId; }
    public int installmentNo() { return installmentNo; }
    public Money amount() { return new Money(amount); }
    public LocalDate dueDate() { return dueDate; }
    public InvoiceStatus status() { return status; }
    public LocalDate paidOn() { return paidOn; }
}
