package com.palak.insurance.claims.infrastructure;

import com.palak.insurance.claims.domain.Claim;
import com.palak.insurance.claims.domain.ClaimStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    List<Claim> findTop100ByOrderByIdDesc();

    /** Claims in a status, highest risk first; claims never scored go last. Sorted in the database, not in memory. */
    @Query("select c from Claim c where c.status = :status order by c.riskScore desc nulls last, c.id desc")
    List<Claim> findQueue(@Param("status") ClaimStatus status, Limit limit);

    List<Claim> findByPolicyIdOrderByIdDesc(Long policyId);

    long countByPolicyId(Long policyId);
}
