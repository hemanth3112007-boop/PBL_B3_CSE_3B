package com.skillloop.claims;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SkillClaimRepository extends JpaRepository<SkillClaim, Long> {
    List<SkillClaim> findByEmployeeId(Long employeeId);
    List<SkillClaim> findByEmployeeIdAndVisibility(Long employeeId, ClaimEnums.VisibilityState visibility);
    Optional<SkillClaim> findByEmployeeIdAndSkillId(Long employeeId, Long skillId);
}
