package com.skillloop.training;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface CertificationRepository extends JpaRepository<Certification, Long> {
    Optional<Certification> findByCertificateNumber(String certificateNumber);
    Optional<Certification> findByEnrollmentId(Long enrollmentId);
    List<Certification> findByEnrollmentTraineeId(Long traineeId);
}

