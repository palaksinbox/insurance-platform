package com.palak.insurance.claims.infrastructure;

import com.palak.insurance.claims.domain.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    List<Claim> findTop100ByOrderByIdDesc();

    List<Claim> findByPolicyIdOrderByIdDesc(Long policyId);

    long countByPolicyId(Long policyId);
}
