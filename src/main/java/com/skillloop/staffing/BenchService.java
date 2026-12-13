package com.skillloop.staffing;

import com.skillloop.audit.AuditService;
import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.claims.ClaimAndVerificationService;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.claims.Evidence;
import com.skillloop.claims.EvidenceRepository;
import com.skillloop.claims.SkillClaim;
import com.skillloop.claims.SkillClaimRepository;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.org.MembershipRepository;
import com.skillloop.skills.Skill;
import com.skillloop.skills.SkillEnums;
import com.skillloop.skills.SkillRepository;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BenchService {

    public static final int MAX_SOFT_LOCK_DAYS = 14;
    public static final int ROLL_OFF_HORIZON_DAYS = 30;
    public static final int MAX_ROLLOFF_SKILLS = 5;

    private final AssignmentRepository assignmentRepository;
    private final AssignedTrainingRepository assignedTrainingRepository;
    private final ProjectRoleRepository projectRoleRepository;
    private final TraineeRepository traineeRepository;
    private final SkillClaimRepository skillClaimRepository;
    private final SkillRepository skillRepository;
    private final EvidenceRepository evidenceRepository;
    private final MembershipRepository membershipRepository;
    private final AuditService auditService;

    public BenchService(
            AssignmentRepository assignmentRepository,
            AssignedTrainingRepository assignedTrainingRepository,
            ProjectRoleRepository projectRoleRepository,
            TraineeRepository traineeRepository,
            SkillClaimRepository skillClaimRepository,
            SkillRepository skillRepository,
            EvidenceRepository evidenceRepository,
            MembershipRepository membershipRepository,
            AuditService auditService) {
        this.assignmentRepository = assignmentRepository;
        this.assignedTrainingRepository = assignedTrainingRepository;
        this.projectRoleRepository = projectRoleRepository;
        this.traineeRepository = traineeRepository;
        this.skillClaimRepository = skillClaimRepository;
        this.skillRepository = skillRepository;
        this.evidenceRepository = evidenceRepository;
        this.membershipRepository = membershipRepository;
        this.auditService = auditService;
    }

    private Set<Long> resolveCallerOrgIds(User caller) {
        if (caller == null || caller.getRole() == Role.ADMIN) return null;
        return membershipRepository.findByUserIdAndActiveTrue(caller.getId()).stream()
                .map(m -> m.getOrganization().getId())
                .collect(Collectors.toSet());
    }

    private void assertProjectAccess(User caller, Project project) {
        Set<Long> allowed = resolveCallerOrgIds(caller);
        if (allowed == null) return;
        boolean matchesOrg = project.getOrganization() != null && allowed.contains(project.getOrganization().getId());
        boolean isOwner = project.getOwningManager() != null && project.getOwningManager().getId().equals(caller.getId());
        if (!matchesOrg && !isOwner) {
            throw new AccessDeniedException("Access denied: project belongs to another organization");
        }
    }

    private void assertEmployeeOrgAccess(User caller, Trainee employee) {
        Set<Long> allowed = resolveCallerOrgIds(caller);
        if (allowed == null) return;
        if (employee.getOrganization() == null || !allowed.contains(employee.getOrganization().getId())) {
            throw new AccessDeniedException("Access denied: employee belongs to another organization");
        }
    }

    @Transactional(readOnly = true)
    public BenchDtos.BenchOverviewView getBenchOverview(User caller) {
        Set<Long> allowed = resolveCallerOrgIds(caller);
        List<Trainee> employees = (allowed == null)
                ? traineeRepository.findByActiveTrue().stream().limit(40).toList()
                : allowed.stream()
                        .flatMap(orgId -> traineeRepository.findByOrganizationIdAndActiveTrue(orgId).stream())
                        .toList();

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        Map<String, Integer> friction = new LinkedHashMap<>();
        for (BenchDtos.FrictionBucket b : BenchDtos.FrictionBucket.values()) friction.put(b.name(), 0);

        List<BenchDtos.BenchEmployeeRow> roster = new ArrayList<>();
        List<BenchDtos.SoftLockView> softLocks = new ArrayList<>();

        int fullyBenched = 0, partialCapacity = 0, rollingOffSoon = 0;
        int activeSoftLocksCount = 0, expiredSoftLocksCount = 0, totalDormantSkills = 0;
        long totalHoldDragDays = 0;

        for (Trainee emp : employees) {
            List<Assignment> empAssignments = assignmentRepository.findByEmployeeIdOrderByDecidedAtDesc(emp.getId());
            int assignedPct = 0, softLockedPct = 0;
            LocalDate earliestRollOff = null, latestEndedDate = null;
            List<BenchDtos.ActiveAllocationSlot> activeSlots = new ArrayList<>();

            for (Assignment a : empAssignments) {
                int pct = a.getAllocationPercent() != null ? a.getAllocationPercent() : 100;
                if (a.isActiveAssigned(today)) {
                    assignedPct += pct;
                    LocalDate effectiveEnd = a.getEndDate() != null ? a.getEndDate() : a.getProjectRole().getProject().getEndDate();
                    Long daysRem = effectiveEnd != null ? ChronoUnit.DAYS.between(today, effectiveEnd) : null;
                    if (effectiveEnd != null && (earliestRollOff == null || effectiveEnd.isBefore(earliestRollOff))) {
                        earliestRollOff = effectiveEnd;
                    }
                    activeSlots.add(new BenchDtos.ActiveAllocationSlot(
                            a.getId(), a.getProjectRole().getId(), a.getProjectRole().getProject().getName(),
                            a.getProjectRole().getTitle(), a.getDecision(), pct, a.getStartDate(),
                            effectiveEnd, null, a.getHoldReason(), false, daysRem));
                } else if (a.getDecision() == Assignment.Decision.PROPOSED) {
                    boolean expired = a.isSoftLockExpired(now);
                    boolean activeHold = a.isActiveSoftLock(now);
                    LocalDateTime endMoment = a.getReleasedAt() != null ? a.getReleasedAt()
                            : (expired && a.getSoftLockExpiresAt() != null ? a.getSoftLockExpiresAt() : now);
                    long dragDays = Math.max(0, ChronoUnit.DAYS.between(a.getDecidedAt(), endMoment));
                    long daysRem = a.getSoftLockExpiresAt() != null
                            ? Math.max(0, ChronoUnit.DAYS.between(now, a.getSoftLockExpiresAt())) : 0;

                    if (activeHold) {
                        softLockedPct += pct;
                        activeSoftLocksCount++;
                        activeSlots.add(new BenchDtos.ActiveAllocationSlot(
                                a.getId(), a.getProjectRole().getId(), a.getProjectRole().getProject().getName(),
                                a.getProjectRole().getTitle(), a.getDecision(), pct, a.getStartDate(),
                                a.getEndDate(), a.getSoftLockExpiresAt(), a.getHoldReason(), true, daysRem));
                    } else if (expired) {
                        expiredSoftLocksCount++;
                        totalHoldDragDays += dragDays;
                    }
                    if (activeHold || expired) {
                        softLocks.add(new BenchDtos.SoftLockView(
                                a.getId(), a.getProjectRole().getId(), a.getProjectRole().getProject().getName(),
                                a.getProjectRole().getTitle(), emp.getId(),
                                emp.getFirstName() + " " + emp.getLastName(),
                                a.getDecidedBy() != null ? a.getDecidedBy().getUsername() : "system",
                                pct, a.getHoldReason() != null ? a.getHoldReason() : a.getRationale(),
                                a.getDecidedAt(), a.getSoftLockExpiresAt(), a.getReleasedAt(),
                                expired, daysRem, dragDays));
                    }
                } else if (a.getDecision() == Assignment.Decision.COMPLETED
                        || (a.getDecision() == Assignment.Decision.ASSIGNED && a.getEndDate() != null && a.getEndDate().isBefore(today))) {
                    LocalDate ended = a.getEndDate() != null ? a.getEndDate()
                            : (a.getReleasedAt() != null ? a.getReleasedAt().toLocalDate() : a.getDecidedAt().toLocalDate());
                    if (latestEndedDate == null || ended.isAfter(latestEndedDate)) latestEndedDate = ended;
                }
            }

            assignedPct = Math.min(100, assignedPct);
            int remainingCap = Math.max(0, 100 - assignedPct);
            int freeCap = Math.max(0, 100 - assignedPct - softLockedPct);
            Long daysUntilRollOff = earliestRollOff != null ? ChronoUnit.DAYS.between(today, earliestRollOff) : null;
            boolean isRollingOff = assignedPct > 0 && daysUntilRollOff != null && daysUntilRollOff >= 0 && daysUntilRollOff <= ROLL_OFF_HORIZON_DAYS;

            int activeTrainingCount = (int) assignedTrainingRepository.findByEmployeeIdOrderByCreatedAtDesc(emp.getId()).stream()
                    .filter(t -> t.getStatus() == AssignedTraining.TrainingStatus.ASSIGNED
                            || t.getStatus() == AssignedTraining.TrainingStatus.IN_PROGRESS
                            || t.getStatus() == AssignedTraining.TrainingStatus.EVIDENCE_SUBMITTED)
                    .count();

            List<SkillClaim> visibleClaims = skillClaimRepository
                    .findByEmployeeIdAndVisibility(emp.getId(), ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);

            List<BenchDtos.SkillFreshnessBadge> freshnessBadges = visibleClaims.stream()
                    .map(c -> new BenchDtos.SkillFreshnessBadge(
                            c.getSkill().getName(),
                            c.resolveEffectiveDepth(),
                            c.computeFreshnessBand(now),
                            c.computeDaysSinceVerified(now),
                            c.getLastArtifactSummary()))
                    .sorted(Comparator.comparing(BenchDtos.SkillFreshnessBadge::skillName))
                    .toList();

            int dormantCount = (int) freshnessBadges.stream()
                    .filter(b -> b.freshnessBand() == ClaimEnums.FreshnessBand.DORMANT)
                    .count();
            totalDormantSkills += dormantCount;

            List<String> visibleSkills = freshnessBadges.stream()
                    .map(BenchDtos.SkillFreshnessBadge::skillName).distinct().toList();

            BenchDtos.BenchStatus benchStatus = (assignedPct == 0 && softLockedPct > 0) ? BenchDtos.BenchStatus.SOFT_LOCKED
                    : (assignedPct == 0) ? BenchDtos.BenchStatus.ON_BENCH
                    : isRollingOff ? BenchDtos.BenchStatus.ROLLING_OFF_SOON
                    : (remainingCap > 0) ? BenchDtos.BenchStatus.PARTIAL_CAPACITY
                    : BenchDtos.BenchStatus.ALLOCATED;

            BenchDtos.FrictionBucket bucket = (remainingCap == 0 && !isRollingOff) ? BenchDtos.FrictionBucket.FULLY_ALLOCATED
                    : isRollingOff ? BenchDtos.FrictionBucket.ROLLING_OFF_UNMATCHED
                    : (softLockedPct > 0 && freeCap < remainingCap) ? BenchDtos.FrictionBucket.BLOCKED_BY_SOFT_HOLD
                    : (activeTrainingCount > 0) ? BenchDtos.FrictionBucket.ACTIVE_UPSKILLING
                    : BenchDtos.FrictionBucket.IDLE_NEEDS_ASSIGNMENT;

            if (assignedPct == 0) fullyBenched++;
            else if (remainingCap > 0) partialCapacity++;
            if (isRollingOff) rollingOffSoon++;
            friction.put(bucket.name(), friction.getOrDefault(bucket.name(), 0) + 1);

            long daysOnBench = (assignedPct == 0 && latestEndedDate != null && !latestEndedDate.isAfter(today))
                    ? ChronoUnit.DAYS.between(latestEndedDate, today) : 0;

            roster.add(new BenchDtos.BenchEmployeeRow(
                    emp.getId(), emp.getFirstName() + " " + emp.getLastName(), emp.getEmail(), emp.getDepartment(),
                    emp.getCurrentRole(), assignedPct, softLockedPct, remainingCap, freeCap,
                    benchStatus, bucket, daysOnBench, earliestRollOff, daysUntilRollOff,
                    activeTrainingCount, dormantCount, visibleSkills, freshnessBadges, activeSlots));
        }

        roster.sort(Comparator.comparingInt(BenchDtos.BenchEmployeeRow::freeCapacityPercent).reversed()
                .thenComparing(BenchDtos.BenchEmployeeRow::employeeName));
        softLocks.sort(Comparator.comparing(BenchDtos.SoftLockView::expired)
                .thenComparing(BenchDtos.SoftLockView::createdAt, Comparator.reverseOrder()));

        return new BenchDtos.BenchOverviewView(
                employees.size(), fullyBenched, partialCapacity, rollingOffSoon,
                activeSoftLocksCount, expiredSoftLocksCount, totalHoldDragDays, totalDormantSkills,
                friction, roster, softLocks);
    }

    @Transactional
    public BenchDtos.SoftLockView createSoftLock(User manager, BenchDtos.CreateSoftLockRequest req) {
        ProjectRole role = projectRoleRepository.findById(req.getProjectRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("ProjectRole", req.getProjectRoleId()));
        // Serialize concurrent soft-locks on the same employee row to prevent over-allocation (>100%)
        Trainee employee = traineeRepository.findByIdForUpdate(req.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", req.getEmployeeId()));
        assertProjectAccess(manager, role.getProject());
        assertEmployeeOrgAccess(manager, employee);

        int duration = req.getDurationDays() != null ? req.getDurationDays() : MAX_SOFT_LOCK_DAYS;
        if (duration < 1 || duration > MAX_SOFT_LOCK_DAYS) {
            throw new IllegalArgumentException("Soft-locks cannot exceed " + MAX_SOFT_LOCK_DAYS + " days (anti-hoarding policy)");
        }

        int requestedPct = req.getAllocationPercent() != null ? req.getAllocationPercent() : 50;
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        int usedCapacity = assignmentRepository.findByEmployeeIdOrderByDecidedAtDesc(employee.getId()).stream()
                .filter(a -> a.isActiveAssigned(today) || a.isActiveSoftLock(now))
                .mapToInt(a -> a.getAllocationPercent() != null ? a.getAllocationPercent() : 100)
                .sum();
        int freeCapacity = Math.max(0, 100 - usedCapacity);
        if (requestedPct > freeCapacity) {
            throw new IllegalArgumentException(
                    String.format("Insufficient free capacity: requested %d%% but employee only has %d%% free capacity",
                            requestedPct, freeCapacity));
        }

        Assignment hold = new Assignment();
        hold.setProjectRole(role);
        hold.setEmployee(employee);
        hold.setDecidedBy(manager);
        hold.setDecision(Assignment.Decision.PROPOSED);
        hold.setRationale("Soft-lock hold: " + req.getHoldReason().trim());
        hold.setHoldReason(req.getHoldReason().trim());
        hold.setAllocationPercent(requestedPct);
        hold.setStartDate(req.getStartDate() != null ? req.getStartDate() : today);
        hold.setEndDate(req.getEndDate() != null ? req.getEndDate() : role.getProject().getEndDate());
        hold.setSoftLockExpiresAt(now.plusDays(duration));

        Assignment saved = assignmentRepository.save(hold);
        auditService.log(employee.getId(), "Assignment", saved.getId(), "CREATE_SOFT_LOCK",
                String.format("Manager %s soft-locked %d%% capacity for %d days on role %s",
                        manager.getUsername(), requestedPct, duration, role.getTitle()));

        return new BenchDtos.SoftLockView(
                saved.getId(), role.getId(), role.getProject().getName(), role.getTitle(),
                employee.getId(), employee.getFirstName() + " " + employee.getLastName(),
                manager.getUsername(), requestedPct, saved.getHoldReason(), saved.getDecidedAt(),
                saved.getSoftLockExpiresAt(), saved.getReleasedAt(), false, duration, 0);
    }

    @Transactional
    public StaffingDtos.AssignmentView convertSoftLockToAssigned(User manager, Long assignmentId) {
        Assignment hold = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment", assignmentId));
        assertProjectAccess(manager, hold.getProjectRole().getProject());
        assertEmployeeOrgAccess(manager, hold.getEmployee());

        LocalDateTime now = LocalDateTime.now();
        if (hold.getDecision() != Assignment.Decision.PROPOSED || hold.getReleasedAt() != null) {
            throw new IllegalStateException("Only an active soft-lock can be converted to ASSIGNED");
        }
        if (hold.isSoftLockExpired(now)) {
            hold.setReleasedAt(hold.getSoftLockExpiresAt());
            assignmentRepository.save(hold);
            throw new IllegalStateException("Soft-lock has already expired and cannot be converted");
        }

        hold.setDecision(Assignment.Decision.ASSIGNED);
        hold.setSoftLockExpiresAt(null);
        Assignment saved = assignmentRepository.save(hold);

        Set<String> reqKeys = hold.getProjectRole().getRequiredSkills().stream()
                .map(s -> s.getNormalizedKey().toLowerCase()).collect(Collectors.toSet());
        for (SkillClaim c : skillClaimRepository.findByEmployeeIdAndVisibility(
                hold.getEmployee().getId(), ClaimEnums.VisibilityState.EMPLOYER_VISIBLE)) {
            if (reqKeys.contains(c.getSkill().getNormalizedKey().toLowerCase())) {
                c.setCitedInCompletedAssignment(true);
                skillClaimRepository.save(c);
            }
        }

        auditService.log(hold.getEmployee().getId(), "Assignment", saved.getId(), "CONVERT_SOFT_LOCK",
                "Manager " + manager.getUsername() + " converted soft-lock into ASSIGNED on role " + hold.getProjectRole().getTitle());

        return new StaffingDtos.AssignmentView(
                saved.getId(), saved.getProjectRole().getId(), saved.getProjectRole().getTitle(),
                saved.getProjectRole().getProject().getName(), saved.getEmployee().getId(),
                saved.getEmployee().getFirstName() + " " + saved.getEmployee().getLastName(),
                saved.getDecidedBy() != null ? saved.getDecidedBy().getUsername() : "system",
                saved.getDecision(), saved.getRationale(), saved.getDecidedAt(),
                saved.getAllocationPercent(), saved.getStartDate(), saved.getEndDate(),
                saved.getSoftLockExpiresAt(), saved.getReleasedAt(), saved.getHoldReason(), false);
    }

    @Transactional
    public StaffingDtos.AssignmentView releaseAllocation(User manager, Long assignmentId, BenchDtos.ReleaseAllocationRequest req) {
        Assignment a = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment", assignmentId));
        assertProjectAccess(manager, a.getProjectRole().getProject());
        assertEmployeeOrgAccess(manager, a.getEmployee());

        String artifactUrl = req != null ? req.getArtifactUrl() : null;
        if (artifactUrl != null && !artifactUrl.isBlank()) {
            String lowerUrl = artifactUrl.trim().toLowerCase();
            if (lowerUrl.startsWith("javascript:") || lowerUrl.startsWith("data:") || lowerUrl.startsWith("vbscript:")
                    || (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://") && !lowerUrl.startsWith("/"))) {
                throw new IllegalArgumentException("Artifact URL must start with http://, https://, or /");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        boolean wasAssigned = a.getDecision() == Assignment.Decision.ASSIGNED;
        a.setReleasedAt(now);
        if (wasAssigned) {
            a.setDecision(Assignment.Decision.COMPLETED);
            a.setEndDate(LocalDate.now());
        }
        String reason = req != null ? req.getReason() : null;
        if (reason != null && !reason.isBlank()) a.setHoldReason(reason.trim());
        Assignment saved = assignmentRepository.save(a);

        List<String> delivered = (req != null && req.getDeliveredSkills() != null)
                ? req.getDeliveredSkills().stream().filter(s -> s != null && !s.isBlank()).map(String::trim).distinct().limit(MAX_ROLLOFF_SKILLS).toList()
                : List.of();
        if (wasAssigned && !delivered.isEmpty()) {
            String summary = (req.getDeliverableSummary() != null && !req.getDeliverableSummary().isBlank())
                    ? req.getDeliverableSummary().trim()
                    : "Delivered on " + a.getProjectRole().getProject().getName() + " (" + a.getProjectRole().getTitle() + ")";
            if (summary.length() > 400) summary = summary.substring(0, 400);

            for (String skillName : delivered) {
                String key = ClaimAndVerificationService.normalizeSkillKey(skillName);
                Skill skill = skillRepository.findByNormalizedKeyIgnoreCase(key)
                        .or(() -> skillRepository.findByNameIgnoreCase(skillName))
                        .orElseGet(() -> skillRepository.save(
                                new Skill(skillName, SkillEnums.SkillCategory.TECHNICAL, "Captured via project roll-off delivery")
                        ));
                SkillClaim claim = skillClaimRepository.findByEmployeeIdAndSkillId(a.getEmployee().getId(), skill.getId())
                        .orElseGet(() -> new SkillClaim(
                                a.getEmployee(),
                                skill,
                                ClaimEnums.ClaimSource.PROJECT_OUTCOME,
                                SkillEnums.ProficiencyLevel.INTERMEDIATE,
                                ClaimEnums.VisibilityState.EMPLOYER_VISIBLE
                        ));
                claim.setSource(ClaimEnums.ClaimSource.PROJECT_OUTCOME);
                claim.setVisibility(ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);
                claim.setVerificationStatus(ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED);
                claim.setVerificationDepth(ClaimEnums.VerificationDepth.PROJECT_DELIVERED);
                claim.setLastVerifiedAt(now);
                claim.setLastArtifactSummary(summary);
                claim.setEvidenceQuote(summary);
                claim.setUpdatedAt(now);
                SkillClaim savedClaim = skillClaimRepository.save(claim);

                Evidence ev = new Evidence(
                        a.getEmployee(),
                        savedClaim,
                        ClaimEnums.EvidenceType.PROJECT_DELIVERABLE,
                        a.getProjectRole().getProject().getName() + " Roll-Off: " + skill.getName(),
                        artifactUrl != null && !artifactUrl.isBlank() ? artifactUrl.trim() : summary,
                        ClaimEnums.VisibilityState.EMPLOYER_VISIBLE
                );
                evidenceRepository.save(ev);
            }
            auditService.log(a.getEmployee().getId(), "Assignment", saved.getId(), "ROLLOFF_CAPABILITY_CAPTURE",
                    "Captured delivered skills [" + String.join(", ", delivered) + "] on roll-off from " + a.getProjectRole().getProject().getName());
        }

        auditService.log(a.getEmployee().getId(), "Assignment", saved.getId(), "RELEASE_ALLOCATION",
                "Manager " + manager.getUsername() + " released allocation on role " + a.getProjectRole().getTitle());

        return new StaffingDtos.AssignmentView(
                saved.getId(), saved.getProjectRole().getId(), saved.getProjectRole().getTitle(),
                saved.getProjectRole().getProject().getName(), saved.getEmployee().getId(),
                saved.getEmployee().getFirstName() + " " + saved.getEmployee().getLastName(),
                saved.getDecidedBy() != null ? saved.getDecidedBy().getUsername() : "system",
                saved.getDecision(), saved.getRationale(), saved.getDecidedAt(),
                saved.getAllocationPercent(), saved.getStartDate(), saved.getEndDate(),
                saved.getSoftLockExpiresAt(), saved.getReleasedAt(), saved.getHoldReason(),
                saved.isSoftLockExpired(now));
    }

    @Transactional
    public BenchDtos.SweepResultView sweepExpiredSoftLocks(User caller) {
        Set<Long> allowed = resolveCallerOrgIds(caller);
        LocalDateTime now = LocalDateTime.now();
        int count = 0;
        for (Assignment a : assignmentRepository
                .findByDecisionAndReleasedAtIsNullAndSoftLockExpiresAtBefore(Assignment.Decision.PROPOSED, now)) {
            Project p = a.getProjectRole().getProject();
            boolean ok = allowed == null
                    || (p.getOrganization() != null && allowed.contains(p.getOrganization().getId()))
                    || (p.getOwningManager() != null && caller != null && p.getOwningManager().getId().equals(caller.getId()));
            if (ok) {
                a.setReleasedAt(a.getSoftLockExpiresAt() != null ? a.getSoftLockExpiresAt() : now);
                assignmentRepository.save(a);
                count++;
            }
        }
        return new BenchDtos.SweepResultView(count, now);
    }
}