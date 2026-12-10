package com.skillloop.org;

import com.skillloop.auth.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MembershipRepository extends JpaRepository<Membership, Long> {
    List<Membership> findByUserIdAndActiveTrue(Long userId);
    List<Membership> findByOrganizationIdAndActiveTrue(Long organizationId);
    Optional<Membership> findByUserIdAndOrganizationIdAndRole(Long userId, Long organizationId, Role role);
    boolean existsByUserIdAndOrganizationIdAndActiveTrue(Long userId, Long organizationId);
}
