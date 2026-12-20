package com.palak.insurance.billing.application;

import com.palak.insurance.billing.domain.Invoice;
import com.palak.insurance.billing.infrastructure.InvoiceRepository;
import com.palak.insurance.policy.events.PolicyIssued;
import com.palak.insurance.shared.error.NotFoundException;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Billing reacts to {@link PolicyIssued}. Guarantees:
 * - runs in the issuing transaction: if this fails, the policy is not issued either;
 * - idempotent: a repeated event creates nothing (checked here, enforced by a unique constraint);
 * - the invoices always add up to exactly the premium.
 */
@Service
public class BillingService {

    private final InvoiceRepository invoices;
    private final Clock clock;

    public BillingService(InvoiceRepository invoices, Clock clock) {
        this.invoices = invoices;
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void onPolicyIssued(PolicyIssued event) {
        if (invoices.existsByPolicyId(event.policyId())) {
            return;
        }
        var amounts = event.paymentPlan().split(event.annualPremium());
        invoices.saveAll(Invoice.schedule(event.policyId(), amounts, event.effectiveDate()));
    }

    @Transactional(readOnly = true)
    public List<Invoice> invoicesFor(Long policyId) {
        return invoices.findByPolicyIdOrderByInstallmentNo(policyId);
    }

    @Transactional
    public Invoice pay(Long invoiceId) {
        Invoice invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> new NotFoundException("Invoice", invoiceId));
        invoice.pay(LocalDate.now(clock));
        return invoice;
    }
}
