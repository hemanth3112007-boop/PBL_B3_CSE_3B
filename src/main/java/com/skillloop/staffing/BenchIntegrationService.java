package com.skillloop.staffing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillloop.audit.AuditService;
import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.org.Membership;
import com.skillloop.org.MembershipRepository;
import com.skillloop.org.Organization;
import com.skillloop.org.OrganizationType;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BenchIntegrationService {

    private static final int MAX_SYNC_ROWS = 200;

    private final BenchService benchService;
    private final AssignmentRepository assignmentRepository;
    private final ProjectRepository projectRepository;
    private final ProjectRoleRepository projectRoleRepository;
    private final TraineeRepository traineeRepository;
    private final MembershipRepository membershipRepository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public BenchIntegrationService(
            BenchService benchService,
            AssignmentRepository assignmentRepository,
            ProjectRepository projectRepository,
            ProjectRoleRepository projectRoleRepository,
            TraineeRepository traineeRepository,
            MembershipRepository membershipRepository,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.benchService = benchService;
        this.assignmentRepository = assignmentRepository;
        this.projectRepository = projectRepository;
        this.projectRoleRepository = projectRoleRepository;
        this.traineeRepository = traineeRepository;
        this.membershipRepository = membershipRepository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    private Set<Long> resolveCallerOrgIds(User caller) {
        if (caller == null || caller.getRole() == Role.ADMIN) return null;
        return membershipRepository.findByUserIdAndActiveTrue(caller.getId()).stream()
                .map(m -> m.getOrganization().getId())
                .collect(Collectors.toSet());
    }

    private Organization resolveDefaultOrg(User caller) {
        if (caller == null) return null;
        List<Membership> memberships = membershipRepository.findByUserIdAndActiveTrue(caller.getId());
        return memberships.stream()
                .filter(m -> m.getOrganization().getType() == OrganizationType.COMPANY)
                .findFirst()
                .or(() -> memberships.stream().findFirst())
                .map(Membership::getOrganization)
                .orElse(null);
    }

    @Transactional
    public BenchIntegrationDtos.CapacitySyncResultView syncCapacityCsv(User caller, BenchIntegrationDtos.CsvSyncRequest req) {
        String raw = req.getCsvContent() != null ? req.getCsvContent().trim() : "";
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("CSV content cannot be empty");
        }
        String[] lines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        if (lines.length < 2) {
            throw new IllegalArgumentException("CSV must include a header row and at least one data row");
        }

        List<String> headers = parseCsvLine(lines[0]).stream().map(h -> h.trim().toLowerCase()).toList();
        Map<String, Integer> col = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) col.put(headers.get(i), i);

        if (!col.containsKey("employeeemail") && !col.containsKey("email")) {
            throw new IllegalArgumentException("CSV header must contain 'employeeEmail' (or 'email')");
        }

        List<BenchIntegrationDtos.CapacitySyncRecord> records = new ArrayList<>();
        for (int r = 1; r < lines.length && records.size() < MAX_SYNC_ROWS; r++) {
            String line = lines[r].trim();
            if (line.isEmpty()) continue;
            List<String> cells = parseCsvLine(line);
            BenchIntegrationDtos.CapacitySyncRecord rec = new BenchIntegrationDtos.CapacitySyncRecord();
            rec.setEmployeeEmail(cell(cells, col, "employeeemail", "email"));
            rec.setProjectName(cell(cells, col, "projectname", "project"));
            rec.setRoleTitle(cell(cells, col, "roletitle", "role"));
            rec.setDecision(cell(cells, col, "decision", "status"));
            String allocStr = cell(cells, col, "allocationpercent", "allocation");
            if (!allocStr.isEmpty()) {
                try { rec.setAllocationPercent(Integer.parseInt(allocStr)); } catch (NumberFormatException ignored) {}
            }
            String startStr = cell(cells, col, "startdate", "start");
            if (!startStr.isEmpty()) {
                try { rec.setStartDate(LocalDate.parse(startStr)); } catch (Exception ignored) {}
            }
            String endStr = cell(cells, col, "enddate", "rolloffdate", "end");
            if (!endStr.isEmpty()) {
                try { rec.setEndDate(LocalDate.parse(endStr)); } catch (Exception ignored) {}
            }
            String lockDaysStr = cell(cells, col, "softlockdays", "holddays");
            if (!lockDaysStr.isEmpty()) {
                try { rec.setSoftLockDays(Integer.parseInt(lockDaysStr)); } catch (NumberFormatException ignored) {}
            }
            rec.setHoldReason(cell(cells, col, "holdreason", "reason", "notes"));
            records.add(rec);
        }

        BenchIntegrationDtos.WebhookSyncRequest wrapper = new BenchIntegrationDtos.WebhookSyncRequest();
        wrapper.setSourceSystem(req.getSourceSystem() != null && !req.getSourceSystem().isBlank()
                ? req.getSourceSystem().trim() : "RUNN_CSV");
        wrapper.setRecords(records);
        return syncCapacityRecords(caller, wrapper);
    }

    @Transactional
    public BenchIntegrationDtos.CapacitySyncResultView syncCapacityRecords(User caller, BenchIntegrationDtos.WebhookSyncRequest req) {
        String source = (req.getSourceSystem() != null && !req.getSourceSystem().isBlank())
                ? req.getSourceSystem().trim() : "EXTERNAL_SYNC";
        List<BenchIntegrationDtos.CapacitySyncRecord> incoming = req.getRecords() != null ? req.getRecords() : List.of();
        if (incoming.size() > MAX_SYNC_ROWS) {
            throw new IllegalArgumentException("Batch exceeds maximum of " + MAX_SYNC_ROWS + " records");
        }

        Set<Long> allowedOrgIds = resolveCallerOrgIds(caller);
        Organization defaultOrg = resolveDefaultOrg(caller);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        List<BenchIntegrationDtos.SyncRowOutcome> outcomes = new ArrayList<>();
        int synced = 0;
        int rejected = 0;

        for (int i = 0; i < incoming.size(); i++) {
            int rowNum = i + 1;
            BenchIntegrationDtos.CapacitySyncRecord rec = incoming.get(i);
            String email = rec.getEmployeeEmail() != null ? rec.getEmployeeEmail().trim() : "";
            String projectName = rec.getProjectName() != null ? rec.getProjectName().trim() : "";
            String roleTitle = (rec.getRoleTitle() != null && !rec.getRoleTitle().isBlank())
                    ? rec.getRoleTitle().trim() : "Synced Delivery Role";

            if (email.isEmpty() || projectName.isEmpty()) {
                rejected++;
                outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "REJECTED",
                        "employeeEmail and projectName are required", null));
                continue;
            }

            Optional<Trainee> empOpt = traineeRepository.findByEmail(email);
            if (empOpt.isEmpty()) {
                List<Trainee> pool = allowedOrgIds != null
                        ? allowedOrgIds.stream()
                                .flatMap(orgId -> traineeRepository.findByOrganizationIdAndActiveTrue(orgId).stream())
                                .toList()
                        : traineeRepository.findByActiveTrue();
                empOpt = pool.stream()
                        .filter(t -> t.getEmail() != null && t.getEmail().equalsIgnoreCase(email))
                        .findFirst();
            }

            if (empOpt.isEmpty()) {
                rejected++;
                outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "REJECTED",
                        "Employee not found in organization scope", null));
                continue;
            }

            Trainee emp = empOpt.get();
            if (allowedOrgIds != null && (emp.getOrganization() == null || !allowedOrgIds.contains(emp.getOrganization().getId()))) {
                rejected++;
                outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "REJECTED",
                        "Access denied: employee belongs to another organization", null));
                continue;
            }

            Assignment.Decision decision = Assignment.Decision.ASSIGNED;
            if (rec.getDecision() != null && !rec.getDecision().isBlank()) {
                try {
                    decision = Assignment.Decision.valueOf(rec.getDecision().trim().toUpperCase());
                } catch (IllegalArgumentException ex) {
                    rejected++;
                    outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "REJECTED",
                            "Invalid decision value: " + rec.getDecision(), null));
                    continue;
                }
            }

            int allocPct = rec.getAllocationPercent() != null ? rec.getAllocationPercent() : 100;
            if (allocPct < 1 || allocPct > 100) {
                rejected++;
                outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "REJECTED",
                        "allocationPercent must be between 1 and 100", null));
                continue;
            }

            int softLockDays = rec.getSoftLockDays() != null ? rec.getSoftLockDays() : BenchService.MAX_SOFT_LOCK_DAYS;
            if (decision == Assignment.Decision.PROPOSED && (softLockDays < 1 || softLockDays > BenchService.MAX_SOFT_LOCK_DAYS)) {
                rejected++;
                outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "REJECTED",
                        "Soft-lock exceeds " + BenchService.MAX_SOFT_LOCK_DAYS + "-day anti-hoarding cap", null));
                continue;
            }

            Organization targetOrg = emp.getOrganization() != null ? emp.getOrganization() : defaultOrg;
            List<Project> orgProjects = targetOrg != null
                    ? projectRepository.findByOrganizationIdOrderByCreatedAtDesc(targetOrg.getId())
                    : projectRepository.findAllByOrderByCreatedAtDesc();

            Project project = orgProjects.stream()
                    .filter(p -> p.getName().equalsIgnoreCase(projectName))
                    .findFirst()
                    .orElseGet(() -> {
                        Project p = new Project();
                        p.setName(projectName);
                        p.setDescription("Imported from " + source);
                        p.setStatus(Project.ProjectStatus.ACTIVE);
                        p.setStartDate(rec.getStartDate() != null ? rec.getStartDate() : today);
                        p.setEndDate(rec.getEndDate());
                        p.setTeamSizeNeeded(1);
                        p.setOwningManager(caller);
                        p.setOrganization(targetOrg);
                        return projectRepository.save(p);
                    });

            ProjectRole role = projectRoleRepository.findByProjectId(project.getId()).stream()
                    .filter(r -> r.getTitle().equalsIgnoreCase(roleTitle))
                    .findFirst()
                    .orElseGet(() -> {
                        ProjectRole r = new ProjectRole();
                        r.setProject(project);
                        r.setTitle(roleTitle);
                        r.setMinAvailabilityPercent(Math.min(100, allocPct));
                        return projectRoleRepository.save(r);
                    });

            List<Assignment> existing = assignmentRepository.findByEmployeeIdOrderByDecidedAtDesc(emp.getId());
            if (decision == Assignment.Decision.ASSIGNED || decision == Assignment.Decision.PROPOSED) {
                int usedOtherRoles = existing.stream()
                        .filter(a -> !a.getProjectRole().getId().equals(role.getId()))
                        .filter(a -> a.isActiveAssigned(today) || a.isActiveSoftLock(now))
                        .mapToInt(a -> a.getAllocationPercent() != null ? a.getAllocationPercent() : 100)
                        .sum();
                if (usedOtherRoles + allocPct > 100) {
                    rejected++;
                    outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "REJECTED",
                            String.format("Overbooked: %d%% already active/held, cannot add %d%%", usedOtherRoles, allocPct), null));
                    continue;
                }
            }

            // Supersede prior open assignment/hold on this exact role
            for (Assignment prev : existing) {
                if (prev.getProjectRole().getId().equals(role.getId()) && prev.getReleasedAt() == null
                        && (prev.getDecision() == Assignment.Decision.ASSIGNED || prev.getDecision() == Assignment.Decision.PROPOSED)) {
                    prev.setReleasedAt(now);
                    assignmentRepository.save(prev);
                }
            }

            Assignment a = new Assignment();
            a.setProjectRole(role);
            a.setEmployee(emp);
            a.setDecidedBy(caller);
            a.setDecision(decision);
            a.setAllocationPercent(allocPct);
            a.setStartDate(rec.getStartDate() != null ? rec.getStartDate() : today);
            a.setEndDate(rec.getEndDate() != null ? rec.getEndDate() : project.getEndDate());
            a.setRationale("Synced from " + source + (rec.getHoldReason() != null && !rec.getHoldReason().isBlank()
                    ? ": " + rec.getHoldReason().trim() : ""));
            a.setHoldReason(rec.getHoldReason() != null && !rec.getHoldReason().isBlank() ? rec.getHoldReason().trim() : null);
            if (decision == Assignment.Decision.PROPOSED) {
                a.setSoftLockExpiresAt(now.plusDays(softLockDays));
            } else if (decision == Assignment.Decision.COMPLETED || decision == Assignment.Decision.REJECTED) {
                a.setReleasedAt(now);
            }
            Assignment saved = assignmentRepository.save(a);
            synced++;
            outcomes.add(new BenchIntegrationDtos.SyncRowOutcome(rowNum, email, "SYNCED",
                    String.format("%s (%d%%) on %s / %s", decision, allocPct, project.getName(), role.getTitle()), saved.getId()));
        }

        auditService.log(null, "BenchCapacitySync", null, "SYNC_EXTERNAL_CAPACITY",
                String.format("Source %s synced %d/%d rows (%d rejected)", source, synced, incoming.size(), rejected));

        return new BenchIntegrationDtos.CapacitySyncResultView(source, incoming.size(), synced, rejected, now, outcomes);
    }

    public BenchIntegrationDtos.AlertDispatchResultView dispatchAlerts(User caller, BenchIntegrationDtos.AlertDispatchRequest req) {
        String channel = (req.getChannel() != null && !req.getChannel().isBlank())
                ? req.getChannel().trim().toUpperCase() : "SLACK";
        int windowHours = req.getHoldExpiryWindowHours() != null
                ? Math.max(1, Math.min(336, req.getHoldExpiryWindowHours())) : 48;
        int horizonDays = req.getRollOffHorizonDays() != null
                ? Math.max(1, Math.min(90, req.getRollOffHorizonDays())) : 30;
        boolean dryRun = req.isDryRun() || req.getWebhookUrl() == null || req.getWebhookUrl().isBlank();

        if (!dryRun) {
            validateSafeWebhookUrl(req.getWebhookUrl());
        }

        BenchDtos.BenchOverviewView overview = benchService.getBenchOverview(caller);
        LocalDateTime now = LocalDateTime.now();
        List<BenchIntegrationDtos.AlertItemView> alerts = new ArrayList<>();

        for (BenchDtos.SoftLockView sl : overview.softLocks()) {
            if (sl.expired()) {
                alerts.add(new BenchIntegrationDtos.AlertItemView(
                        "SOFT_LOCK_EXPIRED", "HIGH", sl.assignmentId(), sl.employeeId(), sl.employeeName(),
                        sl.projectName(), sl.roleTitle(), sl.managerUsername(),
                        String.format("Soft-lock (%d%%) EXPIRED with %dd hold-drag; capacity returned to bench",
                                sl.allocationPercent(), sl.holdDragDays())));
            } else if (sl.releasedAt() == null && sl.expiresAt() != null) {
                long hoursLeft = Math.max(0, ChronoUnit.HOURS.between(now, sl.expiresAt()));
                if (hoursLeft <= windowHours) {
                    alerts.add(new BenchIntegrationDtos.AlertItemView(
                            "SOFT_LOCK_EXPIRING_SOON", "HIGH", sl.assignmentId(), sl.employeeId(), sl.employeeName(),
                            sl.projectName(), sl.roleTitle(), sl.managerUsername(),
                            String.format("Soft-lock (%d%%) expires in %dh; convert to ASSIGNED or release",
                                    sl.allocationPercent(), hoursLeft)));
                }
            }
        }

        for (BenchDtos.BenchEmployeeRow emp : overview.roster()) {
            if (emp.daysUntilRollOff() != null && emp.daysUntilRollOff() >= 0 && emp.daysUntilRollOff() <= horizonDays) {
                BenchDtos.ActiveAllocationSlot primary = emp.activeAllocations().stream()
                        .filter(s -> !s.softLock()).findFirst().orElse(null);
                alerts.add(new BenchIntegrationDtos.AlertItemView(
                        "ROLLING_OFF_SOON",
                        emp.daysUntilRollOff() <= 7 ? "HIGH" : "MEDIUM",
                        primary != null ? primary.assignmentId() : null,
                        emp.employeeId(), emp.employeeName(),
                        primary != null ? primary.projectName() : "Active Allocation",
                        primary != null ? primary.roleTitle() : (emp.currentRole() != null ? emp.currentRole() : "Engineer"),
                        caller.getUsername(),
                        String.format("Rolling off in %dd (%s); schedule 3-minute Roll-Off Capture & next project match",
                                emp.daysUntilRollOff(), emp.nextRollOffDate())));
            }
        }

        String formattedPayload = formatAlertPayload(channel, alerts, now);
        boolean delivered = false;
        int httpStatus = 200;

        if (!dryRun) {
            try {
                HttpRequest httpReq = HttpRequest.newBuilder()
                        .uri(URI.create(req.getWebhookUrl().trim()))
                        .timeout(Duration.ofSeconds(6))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(formattedPayload))
                        .build();
                HttpResponse<String> resp = httpClient.send(httpReq, HttpResponse.BodyHandlers.ofString());
                httpStatus = resp.statusCode();
                delivered = httpStatus >= 200 && httpStatus < 300;
            } catch (Exception ex) {
                httpStatus = 502;
                delivered = false;
            }
        }

        auditService.log(null, "BenchAlerts", null, "DISPATCH_BENCH_ALERTS",
                String.format("Channel %s (%s): %d alert(s) prepared", channel, dryRun ? "dry-run" : "live", alerts.size()));

        return new BenchIntegrationDtos.AlertDispatchResultView(
                channel, dryRun, delivered, httpStatus, alerts.size(), formattedPayload, alerts, now);
    }

    private void validateSafeWebhookUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Webhook URL is required when dryRun is false");
        }
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid webhook URL syntax");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("Webhook URL must use https://");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Webhook URL must include a valid host");
        }
        String lowerHost = host.toLowerCase();
        if (lowerHost.equals("localhost") || lowerHost.endsWith(".local") || lowerHost.endsWith(".internal")
                || lowerHost.equals("metadata.google.internal") || lowerHost.equals("169.254.169.254")) {
            throw new IllegalArgumentException("Webhook host blocked by SSRF protection");
        }
        try {
            for (InetAddress addr : InetAddress.getAllByName(host)) {
                if (isBlockedAddress(addr)) {
                    throw new IllegalArgumentException("Private or loopback webhook address blocked by SSRF protection");
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to verify webhook host safety");
        }
    }

    private boolean isBlockedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
            return true;
        }
        byte[] raw = addr.getAddress();
        if (raw.length == 4) {
            int b0 = raw[0] & 0xFF;
            int b1 = raw[1] & 0xFF;
            // Block 0.0.0.0/8 and CGNAT 100.64.0.0/10
            if (b0 == 0 || (b0 == 100 && b1 >= 64 && b1 <= 127)) {
                return true;
            }
        } else if (raw.length == 16) {
            int b0 = raw[0] & 0xFF;
            // Block IPv6 Unique Local Addresses (fc00::/7)
            if ((b0 & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private String formatAlertPayload(String channel, List<BenchIntegrationDtos.AlertItemView> alerts, LocalDateTime now) {
        try {
            if ("TEAMS".equals(channel)) {
                List<Object> facts = new ArrayList<>();
                for (BenchIntegrationDtos.AlertItemView a : alerts) {
                    Map<String, Object> fact = new LinkedHashMap<>();
                    fact.put("name", "[" + a.severity() + "] " + a.alertType() + " - " + a.employeeName());
                    fact.put("value", a.projectName() + " (" + a.roleTitle() + "): " + a.detail());
                    facts.add(fact);
                }
                Map<String, Object> section = new LinkedHashMap<>();
                section.put("activitySubtitle", "Generated at " + now);
                section.put("facts", facts);

                Map<String, Object> card = new LinkedHashMap<>();
                card.put("@type", "MessageCard");
                card.put("summary", "SkillLoop Bench Governance Alerts (" + alerts.size() + ")");
                card.put("title", "SkillLoop AI Bench & Soft-Lock Alerts");
                card.put("sections", List.of(section));
                return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(card);
            }
            if ("SLACK".equals(channel)) {
                List<Object> blocks = new ArrayList<>();
                blocks.add(Map.of("type", "header", "text", Map.of(
                        "type", "plain_text",
                        "text", "SkillLoop AI Bench Alerts (" + alerts.size() + ")")));
                for (BenchIntegrationDtos.AlertItemView a : alerts) {
                    blocks.add(Map.of("type", "section", "text", Map.of(
                            "type", "mrkdwn",
                            "text", String.format("*[%s] %s* | %s (%s - %s)\n%s",
                                    a.severity(), a.alertType(), a.employeeName(), a.projectName(), a.roleTitle(), a.detail()))));
                }
                if (alerts.isEmpty()) {
                    blocks.add(Map.of("type", "section", "text", Map.of(
                            "type", "mrkdwn", "text", "All bench soft-locks and roll-off horizons are clear.")));
                }
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("text", "SkillLoop AI Bench Alerts (" + alerts.size() + ")");
                payload.put("blocks", blocks);
                return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
            }
            Map<String, Object> generic = new LinkedHashMap<>();
            generic.put("source", "skillloop-ai");
            generic.put("generatedAt", now.toString());
            generic.put("totalAlerts", alerts.size());
            generic.put("alerts", alerts);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(generic);
        } catch (Exception ex) {
            return "{\"alerts\":[]}";
        }
    }
    private String cell(List<String> cells, Map<String, Integer> col, String... names) {
        for (String n : names) {
            Integer idx = col.get(n);
            if (idx != null && idx < cells.size()) {
                return cells.get(idx).trim();
            }
        }
        return "";
    }

    private List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }
}