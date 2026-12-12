package com.skillloop.staffing;

import com.skillloop.audit.AuditService;
import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.claims.ClaimAndVerificationService;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.claims.SkillClaim;
import com.skillloop.claims.SkillClaimRepository;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.org.Membership;
import com.skillloop.org.MembershipRepository;
import com.skillloop.org.Organization;
import com.skillloop.org.OrganizationRepository;
import com.skillloop.org.OrganizationType;
import com.skillloop.skills.Skill;
import com.skillloop.skills.SkillEnums;
import com.skillloop.skills.SkillRepository;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StaffingService {

    private final ProjectRepository projectRepository;
    private final ProjectRoleRepository projectRoleRepository;
    private final StaffingComparisonRepository comparisonRepository;
    private final AssignedTrainingRepository assignedTrainingRepository;
    private final AssignmentRepository assignmentRepository;
    private final SkillRepository skillRepository;
    private final TraineeRepository traineeRepository;
    private final SkillClaimRepository skillClaimRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final ClaimAndVerificationService claimService;
    private final AuditService auditService;

    public StaffingService(
            ProjectRepository projectRepository,
            ProjectRoleRepository projectRoleRepository,
            StaffingComparisonRepository comparisonRepository,
            AssignedTrainingRepository assignedTrainingRepository,
            AssignmentRepository assignmentRepository,
            SkillRepository skillRepository,
            TraineeRepository traineeRepository,
            SkillClaimRepository skillClaimRepository,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            ClaimAndVerificationService claimService,
            AuditService auditService) {
        this.projectRepository = projectRepository;
        this.projectRoleRepository = projectRoleRepository;
        this.comparisonRepository = comparisonRepository;
        this.assignedTrainingRepository = assignedTrainingRepository;
        this.assignmentRepository = assignmentRepository;
        this.skillRepository = skillRepository;
        this.traineeRepository = traineeRepository;
        this.skillClaimRepository = skillClaimRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.claimService = claimService;
        this.auditService = auditService;
    }

    private Set<Long> resolveCallerOrgIds(User caller) {
        if (caller == null || caller.getRole() == Role.ADMIN) {
            return null; // unrestricted
        }
        return membershipRepository.findByUserIdAndActiveTrue(caller.getId()).stream()
                .map(m -> m.getOrganization().getId())
                .collect(Collectors.toSet());
    }

    private void assertProjectAccess(User caller, Project project) {
        Set<Long> allowedOrgIds = resolveCallerOrgIds(caller);
        if (allowedOrgIds == null) return;
        boolean matchesOrg = project.getOrganization() != null && allowedOrgIds.contains(project.getOrganization().getId());
        boolean isOwner = project.getOwningManager() != null && project.getOwningManager().getId().equals(caller.getId());
        if (!matchesOrg && !isOwner) {
            throw new AccessDeniedException("Access denied: project belongs to another organization");
        }
    }

    private void assertEmployeeOrgAccess(User caller, Trainee employee) {
        Set<Long> allowedOrgIds = resolveCallerOrgIds(caller);
        if (allowedOrgIds == null) return;
        if (employee.getOrganization() == null || !allowedOrgIds.contains(employee.getOrganization().getId())) {
            throw new AccessDeniedException("Access denied: employee belongs to another organization");
        }
    }

    @Transactional
    public StaffingDtos.ProjectView createProject(User manager, StaffingDtos.CreateProjectRequest req) {
        Project project = new Project();
        project.setName(req.getName().trim());
        project.setDescription(req.getDescription());
        project.setStartDate(req.getStartDate());
        project.setEndDate(req.getEndDate());
        project.setTeamSizeNeeded(req.getTeamSizeNeeded() != null ? req.getTeamSizeNeeded() : 1);
        project.setOwningManager(manager);
        if (req.getOrganizationId() != null) {
            Organization org = organizationRepository.findById(req.getOrganizationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Organization", req.getOrganizationId()));
            Set<Long> allowed = resolveCallerOrgIds(manager);
            if (allowed != null && !allowed.contains(org.getId())) {
                throw new AccessDeniedException("Access denied: you do not belong to organization " + org.getId());
            }
            project.setOrganization(org);
        } else if (manager != null) {
            List<Membership> memberships = membershipRepository.findByUserIdAndActiveTrue(manager.getId());
            memberships.stream()
                    .filter(m -> m.getOrganization().getType() == OrganizationType.COMPANY)
                    .findFirst()
                    .or(() -> memberships.stream().findFirst())
                    .ifPresent(m -> project.setOrganization(m.getOrganization()));
        }
        Project saved = projectRepository.save(project);
        auditService.log(null, "Project", saved.getId(), "CREATE_PROJECT", "Created project " + saved.getName());
        return toProjectView(saved);
    }

    public List<StaffingDtos.ProjectView> listProjects() {
        return listProjects(null);
    }

    @Transactional(readOnly = true)
    public List<StaffingDtos.ProjectView> listProjects(User caller) {
        Set<Long> allowed = resolveCallerOrgIds(caller);
        return projectRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(p -> allowed == null
                        || (p.getOrganization() != null && allowed.contains(p.getOrganization().getId()))
                        || (p.getOwningManager() != null && caller != null && p.getOwningManager().getId().equals(caller.getId())))
                .map(this::toProjectView)
                .toList();
    }

    @Transactional
    public StaffingDtos.ProjectRoleView addProjectRole(Long projectId, StaffingDtos.CreateProjectRoleRequest req) {
        return addProjectRole(null, projectId, req);
    }

    @Transactional
    public StaffingDtos.ProjectRoleView addProjectRole(User caller, Long projectId, StaffingDtos.CreateProjectRoleRequest req) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
        assertProjectAccess(caller, project);
        ProjectRole role = new ProjectRole();
        role.setProject(project);
        role.setTitle(req.getTitle().trim());
        role.setProficiencyLevel(req.getProficiencyLevel() != null ? req.getProficiencyLevel() : SkillEnums.ProficiencyLevel.INTERMEDIATE);
        role.setMinExperienceYears(req.getMinExperienceYears() != null ? req.getMinExperienceYears() : 0);
        role.setMinAvailabilityPercent(req.getMinAvailabilityPercent() != null ? req.getMinAvailabilityPercent() : 50);
        role.setConstraints(req.getConstraints());
        role.setRequiredSkills(resolveSkills(req.getRequiredSkills()));
        role.setPreferredSkills(resolveSkills(req.getPreferredSkills()));
        ProjectRole saved = projectRoleRepository.save(role);
        return toRoleView(saved);
    }

    @Transactional
    public StaffingDtos.StaffingComparisonView compareCandidates(Long projectRoleId) {
        return compareCandidates(null, projectRoleId);
    }

    @Transactional
    public StaffingDtos.StaffingComparisonView compareCandidates(User caller, Long projectRoleId) {
        ProjectRole role = projectRoleRepository.findById(projectRoleId)
                .orElseThrow(() -> new ResourceNotFoundException("ProjectRole", projectRoleId));
        assertProjectAccess(caller, role.getProject());

        Set<Long> allowed = resolveCallerOrgIds(caller);
        List<Trainee> candidates;
        if (role.getProject().getOrganization() != null) {
            candidates = traineeRepository.findByOrganizationIdAndActiveTrue(role.getProject().getOrganization().getId());
        } else if (allowed != null) {
            candidates = allowed.stream()
                    .flatMap(orgId -> traineeRepository.findByOrganizationIdAndActiveTrue(orgId).stream())
                    .toList();
        } else {
            candidates = traineeRepository.findByActiveTrue().stream().limit(15).toList();
        }

        List<StaffingDtos.CandidateComparisonRow> rows = new ArrayList<>();
        StringBuilder hashBuilder = new StringBuilder(role.getTitle()).append(":");
        role.getRequiredSkills().forEach(s -> hashBuilder.append(s.getNormalizedKey()).append(","));

        for (Trainee emp : candidates) {
            // ONLY read EMPLOYER_VISIBLE claims (privacy boundary enforced!)
            List<SkillClaim> visibleClaims = skillClaimRepository.findByEmployeeIdAndVisibility(
                    emp.getId(), ClaimEnums.VisibilityState.EMPLOYER_VISIBLE
            );
            Map<String, SkillClaim> claimMap = new HashMap<>();
            for (SkillClaim c : visibleClaims) {
                claimMap.put(c.getSkill().getNormalizedKey().toLowerCase(), c);
                hashBuilder.append(emp.getId()).append(":").append(c.getSkill().getNormalizedKey())
                        .append(":").append(c.getVerificationStatus()).append(";");
            }

            List<StaffingDtos.RequirementEvidence> matched = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            List<StaffingDtos.RequirementEvidence> uncertain = new ArrayList<>();

            for (Skill reqSkill : role.getRequiredSkills()) {
                SkillClaim claim = claimMap.get(reqSkill.getNormalizedKey().toLowerCase());
                if (claim == null) {
                    missing.add(reqSkill.getName());
                } else {
                    LocalDateTime evalNow = LocalDateTime.now();
                    ClaimEnums.FreshnessBand freshness = claim.computeFreshnessBand(evalNow);
                    long daysSince = claim.computeDaysSinceVerified(evalNow);
                    ClaimEnums.VerificationDepth depth = claim.resolveEffectiveDepth();
                    StaffingDtos.RequirementEvidence ev = new StaffingDtos.RequirementEvidence(
                            reqSkill.getName(),
                            claim.getVerificationStatus(),
                            claim.getSource(),
                            claim.getEvidenceQuote() != null ? claim.getEvidenceQuote() : "Employer-visible claim",
                            depth,
                            freshness,
                            daysSince
                    );
                    boolean verified = claim.getVerificationStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                            || claim.getVerificationStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED;
                    if (verified && freshness != ClaimEnums.FreshnessBand.DORMANT) {
                        matched.add(ev);
                    } else {
                        uncertain.add(ev);
                        matched.add(ev);
                    }
                }
            }

            int totalReq = role.getRequiredSkills().size();
            double readiness = totalReq == 0 ? 100.0 : Math.round((matched.size() * 1000.0) / totalReq) / 10.0;
            String formula = String.format("(employer_visible_matched / required_skills) * 100 = (%d / %d) * 100 = %.1f%%",
                    matched.size(), totalReq, readiness);
            LocalDate today = LocalDate.now();
            int activeAssignedPct = assignmentRepository.findByEmployeeIdOrderByDecidedAtDesc(emp.getId()).stream()
                    .filter(a -> a.isActiveAssigned(today))
                    .mapToInt(a -> a.getAllocationPercent() != null ? a.getAllocationPercent() : 100)
                    .sum();
            int baseAvail = emp.getAvailabilityPercent() != null ? emp.getAvailabilityPercent() : 100;
            int availPct = activeAssignedPct > 0 ? Math.max(0, 100 - activeAssignedPct) : baseAvail;
            boolean availOk = availPct >= (role.getMinAvailabilityPercent() != null ? role.getMinAvailabilityPercent() : 0);

            rows.add(new StaffingDtos.CandidateComparisonRow(
                    emp.getId(),
                    emp.getFirstName() + " " + emp.getLastName(),
                    emp.getDepartment(),
                    emp.getCurrentRole(),
                    emp.getAvailabilityStatus(),
                    availPct,
                    availOk,
                    matched,
                    missing,
                    uncertain,
                    readiness,
                    formula
            ));
        }

        rows.sort(Comparator.comparingDouble(StaffingDtos.CandidateComparisonRow::readinessPercentage).reversed());

        String currentHash = sha256(hashBuilder.toString());
        StaffingComparison comp = comparisonRepository.findTopByProjectRoleIdOrderByLastRunAtDesc(projectRoleId)
                .orElse(new StaffingComparison(role, currentHash));
        comp.setInputVersionHash(currentHash);
        comp.setLastRunAt(LocalDateTime.now());
        comparisonRepository.save(comp);

        auditService.log(null, "StaffingComparison", projectRoleId, "RUN_STAFFING_COMPARISON",
                "Compared " + rows.size() + " candidates for role " + role.getTitle());

        return new StaffingDtos.StaffingComparisonView(
                role.getId(),
                role.getTitle(),
                comp.getLastRunAt(),
                false,
                rows
        );
    }

    @Transactional
    public StaffingDtos.AssignedTrainingView assignTraining(User manager, StaffingDtos.AssignTrainingRequest req) {
        Trainee employee = traineeRepository.findById(req.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", req.getEmployeeId()));
        ProjectRole role = projectRoleRepository.findById(req.getProjectRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("ProjectRole", req.getProjectRoleId()));
        assertProjectAccess(manager, role.getProject());
        assertEmployeeOrgAccess(manager, employee);

        AssignedTraining training = new AssignedTraining();
        training.setEmployee(employee);
        training.setProjectRole(role);
        training.setAssignedBy(manager);
        training.setTargetSkillName(req.getTargetSkillName().trim());
        training.setRationale(req.getRationale());
        training.setDeadline(req.getDeadline());
        training.setMilestones(req.getMilestones());
        training.setRequiredEvidenceType(req.getRequiredEvidenceType() != null ? req.getRequiredEvidenceType() : ClaimEnums.EvidenceType.CERTIFICATE);
        training.setStatus(AssignedTraining.TrainingStatus.ASSIGNED);

        AssignedTraining saved = assignedTrainingRepository.save(training);
        auditService.log(employee.getId(), "AssignedTraining", saved.getId(), "ASSIGN_TRAINING",
                "Assigned training for " + req.getTargetSkillName() + " toward role " + role.getTitle());
        return toTrainingView(saved);
    }

    public List<StaffingDtos.AssignedTrainingView> getMyAssignedTrainings(User user) {
        Trainee employee = claimService.resolveEmployeeForUser(user);
        return assignedTrainingRepository.findByEmployeeIdOrderByCreatedAtDesc(employee.getId()).stream()
                .map(this::toTrainingView)
                .toList();
    }

    public List<StaffingDtos.AssignedTrainingView> getAllAssignedTrainings() {
        return getAllAssignedTrainings(null);
    }

    @Transactional(readOnly = true)
    public List<StaffingDtos.AssignedTrainingView> getAllAssignedTrainings(User caller) {
        Set<Long> allowed = resolveCallerOrgIds(caller);
        return assignedTrainingRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(t -> {
                    if (allowed == null) return true;
                    Project p = t.getProjectRole().getProject();
                    boolean matchesOrg = p.getOrganization() != null && allowed.contains(p.getOrganization().getId());
                    boolean isOwner = p.getOwningManager() != null && caller != null && p.getOwningManager().getId().equals(caller.getId());
                    return matchesOrg || isOwner;
                })
                .map(this::toTrainingView)
                .toList();
    }

    @Transactional
    public StaffingDtos.AssignedTrainingView submitTrainingEvidence(User user, Long trainingId, StaffingDtos.SubmitTrainingEvidenceRequest req) {
        Trainee employee = claimService.resolveEmployeeForUser(user);
        AssignedTraining training = assignedTrainingRepository.findById(trainingId)
                .orElseThrow(() -> new ResourceNotFoundException("AssignedTraining", trainingId));
        if (!training.getEmployee().getId().equals(employee.getId())) {
            throw new AccessDeniedException("You can only submit evidence for your own assigned training");
        }
        if (training.getStatus() == AssignedTraining.TrainingStatus.MANAGER_APPROVED) {
            throw new IllegalStateException("Approved training cannot be modified");
        }
        if (req.getStatus() != null
                && req.getStatus() != AssignedTraining.TrainingStatus.IN_PROGRESS
                && req.getStatus() != AssignedTraining.TrainingStatus.EVIDENCE_SUBMITTED) {
            throw new AccessDeniedException("Employees can only set training status to IN_PROGRESS or EVIDENCE_SUBMITTED");
        }
        if (req.getEvidenceUrl() != null && !req.getEvidenceUrl().isBlank()) {
            String lowerUrl = req.getEvidenceUrl().trim().toLowerCase();
            if (lowerUrl.startsWith("javascript:") || lowerUrl.startsWith("data:") || lowerUrl.startsWith("vbscript:")
                    || (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://") && !lowerUrl.startsWith("/"))) {
                throw new IllegalArgumentException("Evidence URL must start with http://, https://, or /");
            }
        }
        training.setSubmittedEvidenceTitle(req.getEvidenceTitle());
        training.setSubmittedEvidenceUrl(req.getEvidenceUrl());
        training.setStatus(req.getStatus() != null ? req.getStatus() : AssignedTraining.TrainingStatus.EVIDENCE_SUBMITTED);
        training.setUpdatedAt(LocalDateTime.now());
        AssignedTraining saved = assignedTrainingRepository.save(training);
        return toTrainingView(saved);
    }

    @Transactional
    public StaffingDtos.AssignedTrainingView reviewTrainingEvidence(User manager, Long trainingId, StaffingDtos.ReviewTrainingRequest req) {
        AssignedTraining training = assignedTrainingRepository.findById(trainingId)
                .orElseThrow(() -> new ResourceNotFoundException("AssignedTraining", trainingId));
        assertProjectAccess(manager, training.getProjectRole().getProject());
        if (training.getStatus() != AssignedTraining.TrainingStatus.EVIDENCE_SUBMITTED) {
            throw new IllegalStateException("Completion evidence must be submitted before manager review");
        }
        training.setStatus(req.isApproved() ? AssignedTraining.TrainingStatus.MANAGER_APPROVED : AssignedTraining.TrainingStatus.NEEDS_REVISION);
        training.setManagerReviewNotes(req.getNotes());
        training.setReviewedAt(LocalDateTime.now());
        training.setUpdatedAt(LocalDateTime.now());
        AssignedTraining saved = assignedTrainingRepository.save(training);

        if (req.isApproved()) {
            // Completion evidence changes eligibility: create/update EMPLOYER_VISIBLE, EMPLOYER_CONFIRMED SkillClaim
            String key = ClaimAndVerificationService.normalizeSkillKey(training.getTargetSkillName());
            Skill skill = skillRepository.findByNormalizedKeyIgnoreCase(key)
                    .or(() -> skillRepository.findByNameIgnoreCase(training.getTargetSkillName()))
                    .orElseGet(() -> skillRepository.save(
                            new Skill(training.getTargetSkillName(), SkillEnums.SkillCategory.TECHNICAL, "Skill gained via assigned training")
                    ));
            SkillClaim claim = skillClaimRepository.findByEmployeeIdAndSkillId(training.getEmployee().getId(), skill.getId())
                    .orElseGet(() -> new SkillClaim(
                            training.getEmployee(),
                            skill,
                            ClaimEnums.ClaimSource.COURSE_COMPLETION,
                            SkillEnums.ProficiencyLevel.INTERMEDIATE,
                            ClaimEnums.VisibilityState.EMPLOYER_VISIBLE
                    ));
            claim.setSource(ClaimEnums.ClaimSource.COURSE_COMPLETION);
            claim.setVisibility(ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);
            claim.setVerificationStatus(ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED);
            if (claim.getVerificationDepth() != ClaimEnums.VerificationDepth.PROJECT_DELIVERED) {
                claim.setVerificationDepth(ClaimEnums.VerificationDepth.TRAINING_VERIFIED);
            }
            LocalDateTime verifiedNow = LocalDateTime.now();
            claim.setLastVerifiedAt(verifiedNow);
            claim.setLastArtifactSummary("Approved training: " + training.getSubmittedEvidenceTitle());
            claim.setEvidenceQuote("Approved training evidence: " + training.getSubmittedEvidenceTitle());
            claim.setUpdatedAt(verifiedNow);
            skillClaimRepository.save(claim);
        }

        auditService.log(training.getEmployee().getId(), "AssignedTraining", saved.getId(), "REVIEW_TRAINING_EVIDENCE",
                "Manager " + manager.getUsername() + (req.isApproved() ? " approved " : " requested revision on ") + training.getTargetSkillName());
        return toTrainingView(saved);
    }

    @Transactional
    public StaffingDtos.AssignmentView decideAssignment(User manager, StaffingDtos.CreateAssignmentRequest req) {
        ProjectRole role = projectRoleRepository.findById(req.getProjectRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("ProjectRole", req.getProjectRoleId()));
        Trainee employee = traineeRepository.findById(req.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", req.getEmployeeId()));
        assertProjectAccess(manager, role.getProject());
        assertEmployeeOrgAccess(manager, employee);

        Assignment.Decision decision = req.getDecision() != null ? req.getDecision() : Assignment.Decision.ASSIGNED;
        int allocPct = req.getAllocationPercent() != null ? req.getAllocationPercent() : 100;
        if (allocPct < 1 || allocPct > 100) {
            throw new IllegalArgumentException("allocationPercent must be between 1 and 100");
        }
        if (decision == Assignment.Decision.PROPOSED && req.getSoftLockDays() != null
                && (req.getSoftLockDays() < 1 || req.getSoftLockDays() > BenchService.MAX_SOFT_LOCK_DAYS)) {
            throw new IllegalArgumentException("Soft-locks must be between 1 and " + BenchService.MAX_SOFT_LOCK_DAYS + " days (anti-hoarding policy)");
        }

        LocalDateTime now = LocalDateTime.now();
        for (Assignment prev : assignmentRepository.findByEmployeeIdOrderByDecidedAtDesc(employee.getId())) {
            if (prev.getProjectRole().getId().equals(role.getId()) && prev.getReleasedAt() == null
                    && (prev.getDecision() == Assignment.Decision.ASSIGNED || prev.getDecision() == Assignment.Decision.PROPOSED)) {
                prev.setReleasedAt(now);
                assignmentRepository.save(prev);
            }
        }

        Assignment assignment = new Assignment();
        assignment.setProjectRole(role);
        assignment.setEmployee(employee);
        assignment.setDecidedBy(manager);
        assignment.setDecision(decision);
        assignment.setRationale(req.getRationale());
        assignment.setAllocationPercent(allocPct);
        assignment.setStartDate(req.getStartDate() != null ? req.getStartDate()
                : (role.getProject().getStartDate() != null ? role.getProject().getStartDate() : LocalDate.now()));
        assignment.setEndDate(req.getEndDate() != null ? req.getEndDate() : role.getProject().getEndDate());
        assignment.setHoldReason(req.getHoldReason());
        if (decision == Assignment.Decision.PROPOSED) {
            int days = req.getSoftLockDays() != null ? req.getSoftLockDays() : BenchService.MAX_SOFT_LOCK_DAYS;
            assignment.setSoftLockExpiresAt(now.plusDays(days));
        } else if (decision == Assignment.Decision.COMPLETED || decision == Assignment.Decision.REJECTED) {
            assignment.setReleasedAt(now);
        }
        Assignment saved = assignmentRepository.save(assignment);

        if (saved.getDecision() == Assignment.Decision.ASSIGNED || saved.getDecision() == Assignment.Decision.COMPLETED) {
            Set<String> reqKeys = role.getRequiredSkills().stream()
                    .map(s -> s.getNormalizedKey().toLowerCase())
                    .collect(Collectors.toSet());
            List<SkillClaim> visibleClaims = skillClaimRepository.findByEmployeeIdAndVisibility(
                    employee.getId(), ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);
            for (SkillClaim c : visibleClaims) {
                if (reqKeys.contains(c.getSkill().getNormalizedKey().toLowerCase())) {
                    c.setCitedInCompletedAssignment(true);
                    skillClaimRepository.save(c);
                }
            }
        }

        auditService.log(employee.getId(), "Assignment", saved.getId(), "STAFFING_DECISION",
                "Manager " + manager.getUsername() + " decided " + saved.getDecision() + " for role " + role.getTitle());
        return toAssignmentView(saved);
    }

    public List<StaffingDtos.AssignmentView> listAssignments() {
        return listAssignments(null);
    }

    @Transactional(readOnly = true)
    public List<StaffingDtos.AssignmentView> listAssignments(User caller) {
        Set<Long> allowed = resolveCallerOrgIds(caller);
        return assignmentRepository.findAllByOrderByDecidedAtDesc().stream()
                .filter(a -> {
                    if (allowed == null) return true;
                    Project p = a.getProjectRole().getProject();
                    boolean matchesOrg = p.getOrganization() != null && allowed.contains(p.getOrganization().getId());
                    boolean isOwner = p.getOwningManager() != null && caller != null && p.getOwningManager().getId().equals(caller.getId());
                    return matchesOrg || isOwner;
                })
                .map(this::toAssignmentView)
                .toList();
    }

    private Set<Skill> resolveSkills(List<String> names) {
        Set<Skill> set = new HashSet<>();
        if (names == null) return set;
        for (String n : names) {
            if (n == null || n.isBlank()) continue;
            String key = ClaimAndVerificationService.normalizeSkillKey(n);
            Skill sk = skillRepository.findByNormalizedKeyIgnoreCase(key)
                    .or(() -> skillRepository.findByNameIgnoreCase(n.trim()))
                    .orElseGet(() -> skillRepository.save(new Skill(n.trim(), SkillEnums.SkillCategory.TECHNICAL, "Project role requirement")));
            set.add(sk);
        }
        return set;
    }

    private StaffingDtos.ProjectView toProjectView(Project p) {
        List<StaffingDtos.ProjectRoleView> roles = projectRoleRepository.findByProjectId(p.getId()).stream()
                .map(this::toRoleView)
                .toList();
        return new StaffingDtos.ProjectView(
                p.getId(),
                p.getName(),
                p.getDescription(),
                p.getStatus(),
                p.getStartDate(),
                p.getEndDate(),
                p.getTeamSizeNeeded(),
                p.getOwningManager() != null ? p.getOwningManager().getFullName() : null,
                p.isDemoData(),
                roles
        );
    }

    private StaffingDtos.ProjectRoleView toRoleView(ProjectRole r) {
        return new StaffingDtos.ProjectRoleView(
                r.getId(),
                r.getProject().getId(),
                r.getTitle(),
                r.getRequiredSkills().stream().map(Skill::getName).sorted().toList(),
                r.getPreferredSkills().stream().map(Skill::getName).sorted().toList(),
                r.getProficiencyLevel(),
                r.getMinExperienceYears(),
                r.getMinAvailabilityPercent(),
                r.getConstraints()
        );
    }

    private StaffingDtos.AssignedTrainingView toTrainingView(AssignedTraining t) {
        return new StaffingDtos.AssignedTrainingView(
                t.getId(),
                t.getEmployee().getId(),
                t.getEmployee().getFirstName() + " " + t.getEmployee().getLastName(),
                t.getProjectRole().getId(),
                t.getProjectRole().getTitle(),
                t.getProjectRole().getProject().getName(),
                t.getTargetSkillName(),
                t.getRationale(),
                t.getDeadline(),
                t.getMilestones(),
                t.getRequiredEvidenceType(),
                t.getStatus(),
                t.getSubmittedEvidenceTitle(),
                t.getSubmittedEvidenceUrl(),
                t.getManagerReviewNotes(),
                t.getReviewedAt(),
                t.getCreatedAt()
        );
    }

    private StaffingDtos.AssignmentView toAssignmentView(Assignment a) {
        return new StaffingDtos.AssignmentView(
                a.getId(),
                a.getProjectRole().getId(),
                a.getProjectRole().getTitle(),
                a.getProjectRole().getProject().getName(),
                a.getEmployee().getId(),
                a.getEmployee().getFirstName() + " " + a.getEmployee().getLastName(),
                a.getDecidedBy() != null ? a.getDecidedBy().getUsername() : "system",
                a.getDecision(),
                a.getRationale(),
                a.getDecidedAt(),
                a.getAllocationPercent(),
                a.getStartDate(),
                a.getEndDate(),
                a.getSoftLockExpiresAt(),
                a.getReleasedAt(),
                a.getHoldReason(),
                a.isSoftLockExpired(LocalDateTime.now())
        );
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return Base64.getEncoder().encodeToString(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
