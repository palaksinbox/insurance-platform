package com.palak.insurance.billing.api;

import com.palak.insurance.billing.application.BillingService;
import com.palak.insurance.billing.domain.Invoice;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class BillingController {

    private final BillingService service;

    public BillingController(BillingService service) {
        this.service = service;
    }

    public record InvoiceResponse(Long id, Long policyId, int installmentNo, BigDecimal amount,
                                  LocalDate dueDate, String status, LocalDate paidOn) {

        static InvoiceResponse from(Invoice i) {
            return new InvoiceResponse(i.getId(), i.policyId(), i.installmentNo(), i.amount().amount(),
                    i.dueDate(), i.status().name(), i.paidOn());
        }
    }

    @GetMapping("/policies/{policyId}/invoices")
    public List<InvoiceResponse> invoices(@PathVariable Long policyId) {
        return service.invoicesFor(policyId).stream().map(InvoiceResponse::from).toList();
    }

    @PostMapping("/invoices/{id}/pay")
    public InvoiceResponse pay(@PathVariable Long id) {
        return InvoiceResponse.from(service.pay(id));
    }
}
