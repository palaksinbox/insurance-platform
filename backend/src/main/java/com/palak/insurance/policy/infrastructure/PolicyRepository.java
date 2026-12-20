package com.palak.insurance.policy.infrastructure;

import com.palak.insurance.policy.domain.Policy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PolicyRepository extends JpaRepository<Policy, Long> {

    List<Policy> findTop100ByOrderByIdDesc();
}
