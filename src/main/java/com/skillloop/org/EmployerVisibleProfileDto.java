package com.skillloop.org;

import com.skillloop.claims.ClaimDtos;
import java.time.LocalDate;
import java.util.List;

/**
 * Explicit employer-facing visibility projection.
 * Only fields listed here are serialized to employer/manager endpoints.
 * Private fields (district, gender, dateOfBirth, phone, private explorations, PRIVATE claims) are never included.
 */
public record EmployerVisibleProfileDto(
        Long employeeId,
        String firstName,
        String lastName,
        String department,
        String currentRole,
        String availabilityStatus,
        Integer availabilityPercent,
        LocalDate employmentStartDate,
        boolean demoData,
        List<ClaimDtos.SkillClaimView> employerVisibleClaims,
        List<VisibleCertificateDto> visibleCertificates
) {
    public record VisibleCertificateDto(
            String certificateNumber,
            String courseTitle,
            String grade,
            LocalDate issueDate,
            String status
    ) {}
}
