package com.skillloop.claims;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EvidenceRepository extends JpaRepository<Evidence, Long> {
    List<Evidence> findByEmployeeId(Long employeeId);
    List<Evidence> findBySkillClaimId(Long skillClaimId);
    List<Evidence> findByEmployeeIdAndVisibility(Long employeeId, ClaimEnums.VisibilityState visibility);
}
