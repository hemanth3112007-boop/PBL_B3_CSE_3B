package com.skillloop.training;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TraineeRepository extends JpaRepository<Trainee, Long> {
    Optional<Trainee> findByTraineeCode(String traineeCode);
    Optional<Trainee> findByEmail(String email);
    Optional<Trainee> findByUserId(Long userId);
    List<Trainee> findByActiveTrue();
    List<Trainee> findByDistrictIgnoreCase(String district);
    List<Trainee> findByDistrictIgnoreCaseAndActiveTrue(String district);
    List<Trainee> findByOrganizationIdAndActiveTrue(Long organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trainee t where t.id = :id")
    Optional<Trainee> findByIdForUpdate(@Param("id") Long id);
}