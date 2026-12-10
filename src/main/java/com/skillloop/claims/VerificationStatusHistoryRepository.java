package com.skillloop.claims;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VerificationStatusHistoryRepository extends JpaRepository<VerificationStatusHistory, Long> {
    List<VerificationStatusHistory> findByVerificationRequestIdOrderByChangedAtAsc(Long verificationRequestId);
}
