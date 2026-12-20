package com.palak.insurance.billing.infrastructure;

import com.palak.insurance.billing.domain.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findByPolicyIdOrderByInstallmentNo(Long policyId);

    boolean existsByPolicyId(Long policyId);
}
