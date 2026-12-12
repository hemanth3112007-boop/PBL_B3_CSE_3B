package com.skillloop.staffing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class BenchIntegrationDtos {

    public static class CapacitySyncRecord {
        private String employeeEmail;
        private String projectName;
        private String roleTitle;
        private String decision;
        private Integer allocationPercent;
        private LocalDate startDate;
        private LocalDate endDate;
        private Integer softLockDays;
        private String holdReason;

        public String getEmployeeEmail() { return employeeEmail; }
        public void setEmployeeEmail(String employeeEmail) { this.employeeEmail = employeeEmail; }
        public String getProjectName() { return projectName; }
        public void setProjectName(String projectName) { this.projectName = projectName; }
        public String getRoleTitle() { return roleTitle; }
        public void setRoleTitle(String roleTitle) { this.roleTitle = roleTitle; }
        public String getDecision() { return decision; }
        public void setDecision(String decision) { this.decision = decision; }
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

    public static class WebhookSyncRequest {
        private String sourceSystem = "RUNN_WEBHOOK";
        @NotEmpty(message = "At least one capacity sync record is required")
        private List<CapacitySyncRecord> records;

        public String getSourceSystem() { return sourceSystem; }
        public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
        public List<CapacitySyncRecord> getRecords() { return records; }
        public void setRecords(List<CapacitySyncRecord> records) { this.records = records; }
    }

    public static class CsvSyncRequest {
        private String sourceSystem = "RUNN_CSV";
        @NotBlank(message = "CSV content is required")
        private String csvContent;

        public String getSourceSystem() { return sourceSystem; }
        public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
        public String getCsvContent() { return csvContent; }
        public void setCsvContent(String csvContent) { this.csvContent = csvContent; }
    }

    public static class AlertDispatchRequest {
        private String channel = "SLACK";
        private String webhookUrl;
        private boolean dryRun = true;
        private Integer holdExpiryWindowHours = 48;
        private Integer rollOffHorizonDays = 30;

        public String getChannel() { return channel; }
        public void setChannel(String channel) { this.channel = channel; }
        public String getWebhookUrl() { return webhookUrl; }
        public void setWebhookUrl(String webhookUrl) { this.webhookUrl = webhookUrl; }
        public boolean isDryRun() { return dryRun; }
        public void setDryRun(boolean dryRun) { this.dryRun = dryRun; }
        public Integer getHoldExpiryWindowHours() { return holdExpiryWindowHours; }
        public void setHoldExpiryWindowHours(Integer holdExpiryWindowHours) { this.holdExpiryWindowHours = holdExpiryWindowHours; }
        public Integer getRollOffHorizonDays() { return rollOffHorizonDays; }
        public void setRollOffHorizonDays(Integer rollOffHorizonDays) { this.rollOffHorizonDays = rollOffHorizonDays; }
    }

    public record SyncRowOutcome(
            int rowNumber,
            String employeeEmail,
            String status,
            String message,
            Long assignmentId
    ) {}

    public record CapacitySyncResultView(
            String sourceSystem,
            int processedCount,
            int syncedCount,
            int rejectedCount,
            LocalDateTime syncedAt,
            List<SyncRowOutcome> outcomes
    ) {}

    public record AlertItemView(
            String alertType,
            String severity,
            Long assignmentId,
            Long employeeId,
            String employeeName,
            String projectName,
            String roleTitle,
            String managerUsername,
            String detail
    ) {}

    public record AlertDispatchResultView(
            String channel,
            boolean dryRun,
            boolean delivered,
            int httpStatus,
            int totalAlerts,
            String formattedPayload,
            List<AlertItemView> alerts,
            LocalDateTime generatedAt
    ) {}
}