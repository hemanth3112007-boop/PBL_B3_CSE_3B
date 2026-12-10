package com.skillloop.exploration;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.List;

public class ExplorationDtos {

    public static class CreateTargetRoleRequest {
        @NotBlank(message = "Company name is required")
        private String companyName;
        @NotBlank(message = "Role title is required")
        private String roleTitle;
        private String jobDescriptionText;
        private List<String> requiredSkills;
        private List<String> preferredSkills;
        private String sourceUrl;

        public String getCompanyName() { return companyName; }
        public void setCompanyName(String companyName) { this.companyName = companyName; }
        public String getRoleTitle() { return roleTitle; }
        public void setRoleTitle(String roleTitle) { this.roleTitle = roleTitle; }
        public String getJobDescriptionText() { return jobDescriptionText; }
        public void setJobDescriptionText(String jobDescriptionText) { this.jobDescriptionText = jobDescriptionText; }
        public List<String> getRequiredSkills() { return requiredSkills; }
        public void setRequiredSkills(List<String> requiredSkills) { this.requiredSkills = requiredSkills; }
        public List<String> getPreferredSkills() { return preferredSkills; }
        public void setPreferredSkills(List<String> preferredSkills) { this.preferredSkills = preferredSkills; }
        public String getSourceUrl() { return sourceUrl; }
        public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    }

    public record TargetRoleView(
            Long id,
            String companyName,
            String roleTitle,
            String jobDescriptionText,
            List<String> requiredSkills,
            List<String> preferredSkills,
            String sourceUrl,
            LocalDateTime retrievedAt,
            boolean sourceStale,
            LocalDateTime createdAt
    ) {}

    public record PrivateExplorationView(
            Long id,
            Long targetRoleId,
            String companyName,
            String roleTitle,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> uncertainSkills,
            Double readinessPercentage,
            String readinessFormula,
            String explanation,
            boolean stale,
            LocalDateTime lastRunAt
    ) {}
}
