package com.skillloop.staffing;

import com.skillloop.claims.ClaimEnums;
import com.skillloop.skills.SkillEnums;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class StaffingDtos {

    public static class CreateProjectRequest {
        @NotBlank(message = "Project name is required")
        private String name;
        private String description;
        private LocalDate startDate;
        private LocalDate endDate;
        private Integer teamSizeNeeded = 1;
        private Long organizationId;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
        public Integer getTeamSizeNeeded() { return teamSizeNeeded; }
        public void setTeamSizeNeeded(Integer teamSizeNeeded) { this.teamSizeNeeded = teamSizeNeeded; }
        public Long getOrganizationId() { return organizationId; }
        public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    }

    public static class CreateProjectRoleRequest {
        @NotBlank(message = "Role title is required")
        private String title;
        private List<String> requiredSkills = List.of();
        private List<String> preferredSkills = List.of();
        private SkillEnums.ProficiencyLevel proficiencyLevel = SkillEnums.ProficiencyLevel.INTERMEDIATE;
        private Integer minExperienceYears = 0;
        private Integer minAvailabilityPercent = 50;
        private String constraints;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public List<String> getRequiredSkills() { return requiredSkills; }
        public void setRequiredSkills(List<String> requiredSkills) { this.requiredSkills = requiredSkills; }
        public List<String> getPreferredSkills() { return preferredSkills; }
        public void setPreferredSkills(List<String> preferredSkills) { this.preferredSkills = preferredSkills; }
        public SkillEnums.ProficiencyLevel getProficiencyLevel() { return proficiencyLevel; }
        public void setProficiencyLevel(SkillEnums.ProficiencyLevel proficiencyLevel) { this.proficiencyLevel = proficiencyLevel; }
        public Integer getMinExperienceYears() { return minExperienceYears; }
        public void setMinExperienceYears(Integer minExperienceYears) { this.minExperienceYears = minExperienceYears; }
        public Integer getMinAvailabilityPercent() { return minAvailabilityPercent; }
        public void setMinAvailabilityPercent(Integer minAvailabilityPercent) { this.minAvailabilityPercent = minAvailabilityPercent; }
        public String getConstraints() { return constraints; }
        public void setConstraints(String constraints) { this.constraints = constraints; }
    }

    public static class AssignTrainingRequest {
        @NotNull(message = "Employee ID is required")
        private Long employeeId;
        @NotNull(message = "Project Role ID is required")
        private Long projectRoleId;
        @NotBlank(message = "Target skill name is required")
        private String targetSkillName;
        @NotBlank(message = "Rationale is required")
        private String rationale;
        private LocalDate deadline;
        private String milestones;
        private ClaimEnums.EvidenceType requiredEvidenceType = ClaimEnums.EvidenceType.CERTIFICATE;

        public Long getEmployeeId() { return employeeId; }
        public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
        public Long getProjectRoleId() { return projectRoleId; }
        public void setProjectRoleId(Long projectRoleId) { this.projectRoleId = projectRoleId; }
        public String getTargetSkillName() { return targetSkillName; }
        public void setTargetSkillName(String targetSkillName) { this.targetSkillName = targetSkillName; }
        public String getRationale() { return rationale; }
        public void setRationale(String rationale) { this.rationale = rationale; }
        public LocalDate getDeadline() { return deadline; }
        public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
        public String getMilestones() { return milestones; }
        public void setMilestones(String milestones) { this.milestones = milestones; }
        public ClaimEnums.EvidenceType getRequiredEvidenceType() { return requiredEvidenceType; }
        public void setRequiredEvidenceType(ClaimEnums.EvidenceType requiredEvidenceType) { this.requiredEvidenceType = requiredEvidenceType; }
    }

    public static class SubmitTrainingEvidenceRequest {
        @NotBlank(message = "Evidence title is required")
        private String evidenceTitle;
        private String evidenceUrl;
        private AssignedTraining.TrainingStatus status = AssignedTraining.TrainingStatus.EVIDENCE_SUBMITTED;

        public String getEvidenceTitle() { return evidenceTitle; }
        public void setEvidenceTitle(String evidenceTitle) { this.evidenceTitle = evidenceTitle; }
        public String getEvidenceUrl() { return evidenceUrl; }
        public void setEvidenceUrl(String evidenceUrl) { this.evidenceUrl = evidenceUrl; }
        public AssignedTraining.TrainingStatus getStatus() { return status; }
        public void setStatus(AssignedTraining.TrainingStatus status) { this.status = status; }
    }

    public static class ReviewTrainingRequest {
        private boolean approved;
        private String notes;

        public boolean isApproved() { return approved; }
        public void setApproved(boolean approved) { this.approved = approved; }
        public String getNotes() { return notes; }
        public void setNotes(String notes) { this.notes = notes; }
    }

    public static class CreateAssignmentRequest {
        @NotNull(message = "Project Role ID is required")
        private Long projectRoleId;
        @NotNull(message = "Employee ID is required")
        private Long employeeId;
        private Assignment.Decision decision = Assignment.Decision.ASSIGNED;
        @NotBlank(message = "Rationale is required")
        private String rationale;
        private Integer allocationPercent;
        private LocalDate startDate;
        private LocalDate endDate;
        private Integer softLockDays;
        private String holdReason;

        public Long getProjectRoleId() { return projectRoleId; }
        public void setProjectRoleId(Long projectRoleId) { this.projectRoleId = projectRoleId; }
        public Long getEmployeeId() { return employeeId; }
        public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
        public Assignment.Decision getDecision() { return decision; }
        public void setDecision(Assignment.Decision decision) { this.decision = decision; }
        public String getRationale() { return rationale; }
        public void setRationale(String rationale) { this.rationale = rationale; }
        public Integer getAllocationPercent() { return allocationPercent; }
        public void setAllocationPercent(Integer allocationPercent) { this.allocationPercent = allocationPercent; }
        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
        public Integer getSoftLockDays() { return softLockDays; }
        public void setSoftLockDays(Integer softLockDays) { this.softLockDays = softLockDays; }
        public String getHoldReason() { return holdReason; }
        public void setHoldReason(String holdReason) { this.holdReason = holdReason; }
    }

    public record ProjectRoleView(
            Long id,
            Long projectId,
            String title,
            List<String> requiredSkills,
            List<String> preferredSkills,
            SkillEnums.ProficiencyLevel proficiencyLevel,
            Integer minExperienceYears,
            Integer minAvailabilityPercent,
            String constraints
    ) {}

    public record ProjectView(
            Long id,
            String name,
            String description,
            Project.ProjectStatus status,
            LocalDate startDate,
            LocalDate endDate,
            Integer teamSizeNeeded,
            String owningManagerName,
            boolean demoData,
            List<ProjectRoleView> roles
    ) {}

    public record RequirementEvidence(
            String skillName,
            ClaimEnums.VerificationStatus verificationStatus,
            ClaimEnums.ClaimSource source,
            String evidenceQuote,
            ClaimEnums.VerificationDepth verificationDepth,
            ClaimEnums.FreshnessBand freshnessBand,
            long daysSinceVerified
    ) {}

    public record CandidateComparisonRow(
            Long employeeId,
            String employeeName,
            String department,
            String currentRole,
            String availabilityStatus,
            Integer availabilityPercent,
            boolean availabilityOk,
            List<RequirementEvidence> matchedRequirements,
            List<String> missingRequirements,
            List<RequirementEvidence> uncertainRequirements,
            Double readinessPercentage,
            String readinessFormula
    ) {}

    public record StaffingComparisonView(
            Long projectRoleId,
            String projectRoleTitle,
            LocalDateTime lastRunAt,
            boolean stale,
            List<CandidateComparisonRow> candidates
    ) {}

    public record AssignedTrainingView(
            Long id,
            Long employeeId,
            String employeeName,
            Long projectRoleId,
            String projectRoleTitle,
            String projectName,
            String targetSkillName,
            String rationale,
            LocalDate deadline,
            String milestones,
            ClaimEnums.EvidenceType requiredEvidenceType,
            AssignedTraining.TrainingStatus status,
            String submittedEvidenceTitle,
            String submittedEvidenceUrl,
            String managerReviewNotes,
            LocalDateTime reviewedAt,
            LocalDateTime createdAt
    ) {}

    public record AssignmentView(
            Long id,
            Long projectRoleId,
            String projectRoleTitle,
            String projectName,
            Long employeeId,
            String employeeName,
            String decidedByUsername,
            Assignment.Decision decision,
            String rationale,
            LocalDateTime decidedAt,
            Integer allocationPercent,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime softLockExpiresAt,
            LocalDateTime releasedAt,
            String holdReason,
            boolean expired
    ) {}
}
