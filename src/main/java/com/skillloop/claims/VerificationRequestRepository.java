package com.skillloop.claims;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VerificationRequestRepository extends JpaRepository<VerificationRequest, Long> {
    List<VerificationRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<VerificationRequest> findByStatusOrderByCreatedAtDesc(ClaimEnums.VerificationStatus status);
    List<VerificationRequest> findAllByOrderByCreatedAtDesc();
}
