package com.skillloop.staffing;

import com.skillloop.claims.ClaimEnums;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class BenchDtos {

    public enum BenchStatus {
        ON_BENCH, PARTIAL_CAPACITY, SOFT_LOCKED, ROLLING_OFF_SOON, ALLOCATED
    }

    public enum FrictionBucket {
        ACTIVE_UPSKILLING, BLOCKED_BY_SOFT_HOLD, ROLLING_OFF_UNMATCHED, IDLE_NEEDS_ASSIGNMENT, FULLY_ALLOCATED
    }

    public static class CreateSoftLockRequest {
        @NotNull(message = "Project Role ID is required")
        private Long projectRoleId;
        @NotNull(message = "Employee ID is required")
        private Long employeeId;
        @Min(value = 10, message = "Allocation must be at least 10%")
        @Max(value = 100, message = "Allocation cannot exceed 100%")
        private Integer allocationPercent = 50;
        private Integer durationDays = 14;
        @NotBlank(message = "Hold reason is required")
        private String holdReason;
        private LocalDate startDate;
        private LocalDate endDate;

        public Long getProjectRoleId() { return projectRoleId; }
        public void setProjectRoleId(Long projectRoleId) { this.projectRoleId = projectRoleId; }
        public Long getEmployeeId() { return employeeId; }
        public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
        public Integer getAllocationPercent() { return allocationPercent; }
        public void setAllocationPercent(Integer allocationPercent) { this.allocationPercent = allocationPercent; }
        public Integer getDurationDays() { return durationDays; }
        public void setDurationDays(Integer durationDays) { this.durationDays = durationDays; }
        public String getHoldReason() { return holdReason; }
        public void setHoldReason(String holdReason) { this.holdReason = holdReason; }
        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    }

    public static class ReleaseAllocationRequest {
        private String reason;
        private List<String> deliveredSkills;
        private String deliverableSummary;
        private String artifactUrl;

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        public List<String> getDeliveredSkills() { return deliveredSkills; }
        public void setDeliveredSkills(List<String> deliveredSkills) { this.deliveredSkills = deliveredSkills; }
        public String getDeliverableSummary() { return deliverableSummary; }
        public void setDeliverableSummary(String deliverableSummary) { this.deliverableSummary = deliverableSummary; }
        public String getArtifactUrl() { return artifactUrl; }
        public void setArtifactUrl(String artifactUrl) { this.artifactUrl = artifactUrl; }
    }

    public record SkillFreshnessBadge(
            String skillName,
            ClaimEnums.VerificationDepth verificationDepth,
            ClaimEnums.FreshnessBand freshnessBand,
            long daysSinceVerified,
            String lastArtifactSummary
    ) {}

    public record ActiveAllocationSlot(
            Long assignmentId, Long projectRoleId, String projectName, String roleTitle,
            Assignment.Decision decision, Integer allocationPercent, LocalDate startDate,
            LocalDate endDate, LocalDateTime softLockExpiresAt, String holdReason,
            boolean softLock, Long daysRemaining
    ) {}

    public record BenchEmployeeRow(
            Long employeeId, String employeeName, String employeeEmail, String department, String currentRole,
            int activeAssignedPercent, int softLockedPercent, int remainingCapacityPercent,
            int freeCapacityPercent, BenchStatus benchStatus, FrictionBucket frictionBucket,
            long daysOnBench, LocalDate nextRollOffDate, Long daysUntilRollOff,
            int activeTrainingCount, int dormantSkillsCount,
            List<String> employerVisibleSkills,
            List<SkillFreshnessBadge> skillFreshness,
            List<ActiveAllocationSlot> activeAllocations
    ) {}

    public record SoftLockView(
            Long assignmentId, Long projectRoleId, String projectName, String roleTitle,
            Long employeeId, String employeeName, String managerUsername, int allocationPercent,
            String holdReason, LocalDateTime createdAt, LocalDateTime expiresAt,
            LocalDateTime releasedAt, boolean expired, long daysRemaining, long holdDragDays
    ) {}

    public record BenchOverviewView(
            int totalOrgEmployees, int fullyBenchedCount, int partialCapacityCount,
            int rollingOffSoonCount, int activeSoftLocksCount, int expiredSoftLocksCount,
            long totalHoldDragDays, int totalDormantSkillsCount,
            Map<String, Integer> frictionBreakdown,
            List<BenchEmployeeRow> roster, List<SoftLockView> softLocks
    ) {}

    public record SweepResultView(int sweptCount, LocalDateTime sweptAt) {}
}