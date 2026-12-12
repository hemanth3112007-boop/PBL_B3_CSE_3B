package com.skillloop.claims;

import com.skillloop.audit.AuditService;
import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.org.Membership;
import com.skillloop.org.MembershipRepository;
import com.skillloop.org.Organization;
import com.skillloop.org.OrganizationRepository;
import com.skillloop.employment.EmploymentOutcome;
import com.skillloop.employment.EmploymentOutcomeRepository;
import com.skillloop.skills.AiSkillExtractionService;
import com.skillloop.skills.Skill;
import com.skillloop.skills.SkillEnums;
import com.skillloop.skills.SkillRepository;
import com.skillloop.training.Certification;
import com.skillloop.training.CertificationRepository;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ClaimAndVerificationService {

    private final SkillClaimRepository skillClaimRepository;
    private final EvidenceRepository evidenceRepository;
    private final VerificationRequestRepository verificationRequestRepository;
    private final VerificationStatusHistoryRepository historyRepository;
    private final SkillRepository skillRepository;
    private final TraineeRepository traineeRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final AuditService auditService;
    private final AiSkillExtractionService aiExtractionService;
    private final CertificationRepository certificationRepository;
    private final EmploymentOutcomeRepository employmentOutcomeRepository;

    public ClaimAndVerificationService(
            SkillClaimRepository skillClaimRepository,
            EvidenceRepository evidenceRepository,
            VerificationRequestRepository verificationRequestRepository,
            VerificationStatusHistoryRepository historyRepository,
            SkillRepository skillRepository,
            TraineeRepository traineeRepository,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            AuditService auditService,
            AiSkillExtractionService aiExtractionService,
            CertificationRepository certificationRepository,
            EmploymentOutcomeRepository employmentOutcomeRepository) {
        this.skillClaimRepository = skillClaimRepository;
        this.evidenceRepository = evidenceRepository;
        this.verificationRequestRepository = verificationRequestRepository;
        this.historyRepository = historyRepository;
        this.skillRepository = skillRepository;
        this.traineeRepository = traineeRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.auditService = auditService;
        this.aiExtractionService = aiExtractionService;
        this.certificationRepository = certificationRepository;
        this.employmentOutcomeRepository = employmentOutcomeRepository;
    }

    public Trainee resolveEmployeeForUser(User user) {
        return traineeRepository.findByUserId(user.getId())
                .or(() -> traineeRepository.findByEmail(user.getEmail())
                        .filter(t -> t.getUser() == null || t.getUser().getId().equals(user.getId())))
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found for user: " + user.getUsername()));
    }

    public List<ClaimDtos.SkillClaimView> getMyClaims(User user) {
        Trainee employee = resolveEmployeeForUser(user);
        return skillClaimRepository.findByEmployeeId(employee.getId()).stream()
                .map(this::toClaimView)
                .toList();
    }

    public List<ClaimDtos.SkillClaimView> getEmployerVisibleClaims(Long employeeId) {
        return skillClaimRepository.findByEmployeeIdAndVisibility(employeeId, ClaimEnums.VisibilityState.EMPLOYER_VISIBLE)
                .stream()
                .map(c -> toClaimView(c, true))
                .toList();
    }

    @Transactional
    public ClaimDtos.SkillClaimView createOrUpdateClaim(User user, ClaimDtos.CreateClaimRequest req) {
        Trainee employee = resolveEmployeeForUser(user);
        String normalizedKey = normalizeSkillKey(req.getSkillName());
        Skill skill = skillRepository.findByNormalizedKeyIgnoreCase(normalizedKey)
                .or(() -> skillRepository.findByNameIgnoreCase(req.getSkillName().trim()))
                .orElseGet(() -> skillRepository.save(
                        new Skill(req.getSkillName().trim(), SkillEnums.SkillCategory.TECHNICAL, "Employee-claimed skill")
                ));

        boolean isPrivileged = user.getRole() == Role.ADMIN || user.getRole() == Role.INSTITUTE_STAFF;
        ClaimEnums.ClaimSource safeSource = isPrivileged && req.getSource() != null
                ? req.getSource()
                : ClaimEnums.ClaimSource.SELF_REPORTED;

        Optional<SkillClaim> existingOpt = skillClaimRepository.findByEmployeeIdAndSkillId(employee.getId(), skill.getId());
        ClaimEnums.VisibilityState previousVisibility = existingOpt.map(SkillClaim::getVisibility).orElse(null);
        SkillClaim claim = existingOpt
                .orElseGet(() -> new SkillClaim(employee, skill, safeSource, req.getProficiency(), req.getVisibility()));

        boolean substantiveChange = false;
        if (req.getProficiency() != null && req.getProficiency() != claim.getProficiency()) {
            claim.setProficiency(req.getProficiency());
            substantiveChange = true;
        }
        if (req.getEvidenceQuote() != null && !req.getEvidenceQuote().equals(claim.getEvidenceQuote())) {
            claim.setEvidenceQuote(req.getEvidenceQuote());
            substantiveChange = true;
        }
        if (substantiveChange && (claim.getVerificationStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                || claim.getVerificationStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED)) {
            claim.setVerificationStatus(ClaimEnums.VerificationStatus.UNVERIFIED);
            claim.setVerificationDepth(ClaimEnums.VerificationDepth.SELF_CLAIMED);
            claim.setLastVerifiedAt(null);
        }
        if (req.getVisibility() != null) {
            if ((req.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN || req.getVisibility() == ClaimEnums.VisibilityState.PRIVATE)
                    && claim.isCitedInCompletedAssignment()) {
                throw new IllegalStateException("Cannot hide or withdraw a claim cited in a completed assignment");
            }
            claim.setVisibility(req.getVisibility());
            if (req.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN) {
                claim.setWithdrawnAt(LocalDateTime.now());
            }
        }
        claim.setCorrectedByEmployee(true);
        claim.setUpdatedAt(LocalDateTime.now());
        SkillClaim saved = skillClaimRepository.save(claim);
        logVisibilityTransitionIfNeeded(employee.getId(), saved, previousVisibility);
        return toClaimView(saved);
    }

    @Transactional
    public ClaimDtos.SkillClaimView updateClaim(User user, Long claimId, ClaimDtos.UpdateClaimRequest req) {
        Trainee employee = resolveEmployeeForUser(user);
        SkillClaim claim = skillClaimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", claimId));
        if (!claim.getEmployee().getId().equals(employee.getId())) {
            throw new AccessDeniedException("You can only edit your own skill claims");
        }
        ClaimEnums.VisibilityState previousVisibility = claim.getVisibility();
        boolean substantiveChange = false;
        if (req.getProficiency() != null && req.getProficiency() != claim.getProficiency()) {
            claim.setProficiency(req.getProficiency());
            substantiveChange = true;
        }
        if (req.getEvidenceQuote() != null && !req.getEvidenceQuote().equals(claim.getEvidenceQuote())) {
            claim.setEvidenceQuote(req.getEvidenceQuote());
            substantiveChange = true;
        }
        if (substantiveChange && (claim.getVerificationStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                || claim.getVerificationStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED)) {
            claim.setVerificationStatus(ClaimEnums.VerificationStatus.UNVERIFIED);
            claim.setVerificationDepth(ClaimEnums.VerificationDepth.SELF_CLAIMED);
            claim.setLastVerifiedAt(null);
        }
        if (req.getVisibility() != null) {
            if ((req.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN || req.getVisibility() == ClaimEnums.VisibilityState.PRIVATE)
                    && claim.isCitedInCompletedAssignment()) {
                throw new IllegalStateException("Cannot hide or withdraw a claim cited in a completed assignment");
            }
            claim.setVisibility(req.getVisibility());
            if (req.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN) {
                claim.setWithdrawnAt(LocalDateTime.now());
            }
        }
        claim.setCorrectedByEmployee(true);
        claim.setUpdatedAt(LocalDateTime.now());
        SkillClaim saved = skillClaimRepository.save(claim);
        logVisibilityTransitionIfNeeded(employee.getId(), saved, previousVisibility);
        return toClaimView(saved);
    }

    private void logVisibilityTransitionIfNeeded(Long employeeId, SkillClaim saved, ClaimEnums.VisibilityState previous) {
        if (previous == saved.getVisibility()) return;
        if (saved.getVisibility() == ClaimEnums.VisibilityState.EMPLOYER_VISIBLE) {
            auditService.log(employeeId, "SkillClaim", saved.getId(), "SUBMIT_TO_EMPLOYER",
                    "Skill claim '" + saved.getSkill().getName() + "' set to employer-visible");
        } else if (saved.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN) {
            auditService.log(employeeId, "SkillClaim", saved.getId(), "WITHDRAW_VISIBILITY",
                    "Skill claim '" + saved.getSkill().getName() + "' visibility withdrawn");
        }
    }

    @Transactional
    public ClaimDtos.SkillClaimView submitClaimToEmployer(User user, Long claimId) {
        Trainee employee = resolveEmployeeForUser(user);
        SkillClaim claim = skillClaimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", claimId));
        if (!claim.getEmployee().getId().equals(employee.getId())) {
            throw new AccessDeniedException("You can only submit your own skill claims");
        }
        claim.setVisibility(ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);
        claim.setUpdatedAt(LocalDateTime.now());
        SkillClaim saved = skillClaimRepository.save(claim);
        auditService.log(employee.getId(), "SkillClaim", saved.getId(), "SUBMIT_TO_EMPLOYER",
                "Employee explicitly submitted skill claim '" + saved.getSkill().getName() + "' to employer-visible profile");
        return toClaimView(saved);
    }

    @Transactional
    public ClaimDtos.SkillClaimView withdrawClaimVisibility(User user, Long claimId) {
        Trainee employee = resolveEmployeeForUser(user);
        SkillClaim claim = skillClaimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", claimId));
        if (!claim.getEmployee().getId().equals(employee.getId())) {
            throw new AccessDeniedException("You can only withdraw your own skill claims");
        }
        if (claim.isCitedInCompletedAssignment()) {
            throw new IllegalStateException("Cannot withdraw visibility of a claim cited in a completed assignment");
        }
        claim.setVisibility(ClaimEnums.VisibilityState.WITHDRAWN);
        claim.setWithdrawnAt(LocalDateTime.now());
        claim.setUpdatedAt(LocalDateTime.now());
        SkillClaim saved = skillClaimRepository.save(claim);
        auditService.log(employee.getId(), "SkillClaim", saved.getId(), "WITHDRAW_VISIBILITY",
                "Employee withdrew visibility of skill claim '" + saved.getSkill().getName() + "'");
        return toClaimView(saved);
    }

    @Transactional
    public void syncResumeExtractedClaims(Trainee employee, List<String> skillNames, String modelName, String promptVersion) {
        if (skillNames == null) return;
        for (String name : skillNames) {
            if (name == null || name.isBlank()) continue;
            String key = normalizeSkillKey(name);
            Optional<Skill> skillOpt = skillRepository.findByNormalizedKeyIgnoreCase(key)
                    .or(() -> skillRepository.findByNameIgnoreCase(name.trim()));
            if (skillOpt.isEmpty()) {
                // Only curated taxonomy skills may be auto-materialized; arbitrary model output never creates Skill rows
                Optional<String> canonical = aiExtractionService.findCanonicalTaxonomySkill(name);
                if (canonical.isEmpty()) continue;
                String canonicalName = canonical.get();
                skillOpt = Optional.of(skillRepository.findByNormalizedKeyIgnoreCase(normalizeSkillKey(canonicalName))
                        .orElseGet(() -> skillRepository.save(
                                new Skill(canonicalName, aiExtractionService.categorizeSkill(canonicalName), "Curated SkillLoop taxonomy skill")
                        )));
            }
            Skill skill = skillOpt.get();
            Optional<SkillClaim> existing = skillClaimRepository.findByEmployeeIdAndSkillId(employee.getId(), skill.getId());
            if (existing.isEmpty()) {
                SkillClaim claim = new SkillClaim(
                        employee,
                        skill,
                        ClaimEnums.ClaimSource.RESUME_EXTRACTED,
                        SkillEnums.ProficiencyLevel.INTERMEDIATE,
                        ClaimEnums.VisibilityState.PRIVATE
                );
                claim.setExtractionConfidence(0.85);
                claim.setModelName(modelName);
                claim.setPromptVersion(promptVersion);
                claim.setExtractedAt(LocalDateTime.now());
                skillClaimRepository.save(claim);
            }
        }
    }

    @Transactional
    public ClaimDtos.EvidenceView addEvidence(User user, ClaimDtos.CreateEvidenceRequest req) {
        Trainee employee = resolveEmployeeForUser(user);
        SkillClaim claim = null;
        if (req.getUrlOrReference() != null && !req.getUrlOrReference().isBlank()) {
            String lowerUrl = req.getUrlOrReference().trim().toLowerCase();
            if (lowerUrl.startsWith("javascript:") || lowerUrl.startsWith("data:") || lowerUrl.startsWith("vbscript:")) {
                throw new IllegalArgumentException("Unsafe URL scheme in evidence reference");
            }
        }
        if (req.getSkillClaimId() != null) {
            claim = skillClaimRepository.findById(req.getSkillClaimId())
                    .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", req.getSkillClaimId()));
            if (!claim.getEmployee().getId().equals(employee.getId())) {
                throw new AccessDeniedException("You can only attach evidence to your own claims");
            }
        }
        Evidence ev = new Evidence(employee, claim, req.getEvidenceType(), req.getTitle(), req.getUrlOrReference(), req.getVisibility());
        Evidence saved = evidenceRepository.save(ev);
        return toEvidenceView(saved);
    }

    @Transactional
    public ClaimDtos.VerificationRequestView createVerificationRequest(User user, ClaimDtos.CreateVerificationRequest req) {
        if (!req.isConsentGiven()) {
            throw new IllegalArgumentException("Explicit consent is required before submitting a verification request");
        }
        Trainee employee = resolveEmployeeForUser(user);

        SkillClaim ownedClaim = null;
        if (req.getSubjectType() == ClaimEnums.SubjectType.SKILL_CLAIM) {
            ownedClaim = skillClaimRepository.findById(req.getSubjectId())
                    .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", req.getSubjectId()));
            if (!ownedClaim.getEmployee().getId().equals(employee.getId())) {
                throw new AccessDeniedException("You can only request verification for your own skill claims");
            }
        } else if (req.getSubjectType() == ClaimEnums.SubjectType.CERTIFICATION) {
            Certification cert = certificationRepository.findById(req.getSubjectId())
                    .orElseThrow(() -> new ResourceNotFoundException("Certification", req.getSubjectId()));
            if (cert.getEnrollment() == null || !cert.getEnrollment().getTrainee().getId().equals(employee.getId())) {
                throw new AccessDeniedException("You can only request verification for your own certifications");
            }
        } else if (req.getSubjectType() == ClaimEnums.SubjectType.EMPLOYMENT_OUTCOME) {
            EmploymentOutcome outcome = employmentOutcomeRepository.findById(req.getSubjectId())
                    .orElseThrow(() -> new ResourceNotFoundException("EmploymentOutcome", req.getSubjectId()));
            if (outcome.getTrainee() == null || !outcome.getTrainee().getId().equals(employee.getId())) {
                throw new AccessDeniedException("You can only request verification for your own employment outcomes");
            }
        }

        ClaimEnums.ContactProvenance requestedProv = req.getContactProvenance() != null
                ? req.getContactProvenance()
                : ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED;
        ClaimEnums.ContactProvenance effectiveProv = resolveSafeProvenance(
                user, requestedProv, req.getIssuerName(), req.getIssuerContactEmail());

        VerificationRequest vr = new VerificationRequest();
        vr.setEmployee(employee);
        vr.setSubjectType(req.getSubjectType());
        vr.setSubjectId(req.getSubjectId());
        vr.setIssuerName(req.getIssuerName());
        vr.setIssuerContactEmail(req.getIssuerContactEmail());
        vr.setContactProvenance(effectiveProv);
        vr.setCertificateOrRefId(req.getCertificateOrRefId());
        vr.setConsentGiven(true);
        vr.setVisibilityChoice(req.getVisibilityChoice() != null ? req.getVisibilityChoice() : ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);
        vr.setStatus(ClaimEnums.VerificationStatus.PENDING);

        VerificationRequest saved = verificationRequestRepository.save(vr);
        historyRepository.save(new VerificationStatusHistory(saved, null, ClaimEnums.VerificationStatus.PENDING, user.getUsername(), "Initial submission"));

        if (ownedClaim != null) {
            ClaimEnums.VisibilityState prevVis = ownedClaim.getVisibility();
            ownedClaim.setVerificationStatus(ClaimEnums.VerificationStatus.PENDING);
            if (req.getVisibilityChoice() != null) {
                ownedClaim.setVisibility(req.getVisibilityChoice());
            }
            ownedClaim.setUpdatedAt(LocalDateTime.now());
            SkillClaim savedClaim = skillClaimRepository.save(ownedClaim);
            logVisibilityTransitionIfNeeded(employee.getId(), savedClaim, prevVis);
        }
        return toVerificationView(saved);
    }

    private ClaimEnums.ContactProvenance resolveSafeProvenance(
            User user, ClaimEnums.ContactProvenance requested, String issuerName, String contactEmail) {
        if (requested == ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED) {
            return ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED;
        }
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.INSTITUTE_STAFF) {
            return requested;
        }
        if (issuerName != null && !issuerName.isBlank() && contactEmail != null && contactEmail.contains("@")) {
            String domain = contactEmail.substring(contactEmail.lastIndexOf('@') + 1).trim().toLowerCase();
            String cleanIssuer = issuerName.trim();
            boolean matchesIssuerOrgDomain = organizationRepository.findByNameIgnoreCase(cleanIssuer)
                    .filter(Organization::isActive)
                    .map(Organization::getDomain)
                    .filter(d -> d != null && !d.isBlank())
                    .map(d -> d.trim().equalsIgnoreCase(domain))
                    .orElse(false);
            if (matchesIssuerOrgDomain) {
                return requested;
            }
        }
        return ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED;
    }

    @Transactional
    public ClaimDtos.VerificationRequestView reviewVerificationRequest(User reviewer, Long requestId, ClaimDtos.ReviewVerificationRequest req) {
        // Guardrail: AI must never be able to mark a claim verified
        if (req.isInitiatedByAi()) {
            throw new IllegalStateException("AI cannot mark a claim or verification request as verified");
        }

        VerificationRequest vr = verificationRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("VerificationRequest", requestId));

        if (reviewer.getRole() == Role.EMPLOYER || reviewer.getRole() == Role.MANAGER) {
            if (!isVerificationVisibleToEmployer(reviewer, vr)) {
                throw new AccessDeniedException("Access denied: verification request is outside your organization scope");
            }
        }

        // Guardrail: Claimant-supplied contact email cannot reach INDEPENDENTLY_CORROBORATED
        if (req.getNewStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED
                && vr.getContactProvenance() == ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED) {
            throw new IllegalArgumentException("Contact supplied only by claimant cannot reach INDEPENDENTLY_CORROBORATED");
        }

        ClaimEnums.VerificationStatus previous = vr.getStatus();
        if (previous == req.getNewStatus()) {
            throw new IllegalStateException("Verification request is already in status " + previous);
        }
        if ((previous == ClaimEnums.VerificationStatus.REJECTED || previous == ClaimEnums.VerificationStatus.EXPIRED)
                && (req.getNewStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                || req.getNewStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED)) {
            throw new IllegalStateException("Rejected or expired verification requests must be appealed before confirmation");
        }
        if ((previous == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                || previous == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED)
                && (req.getNewStatus() == ClaimEnums.VerificationStatus.PENDING
                || req.getNewStatus() == ClaimEnums.VerificationStatus.DELIVERED
                || req.getNewStatus() == ClaimEnums.VerificationStatus.UNVERIFIED)) {
            throw new IllegalStateException("Confirmed verification requests cannot revert to " + req.getNewStatus());
        }
        vr.setStatus(req.getNewStatus());
        vr.setReviewerNotes(req.getReviewerNotes());
        vr.setConflictFlag(req.isConflictFlag());
        vr.setConflictDetails(req.getConflictDetails());
        vr.setReviewedBy(reviewer.getUsername());
        vr.setReviewedAt(LocalDateTime.now());
        vr.setUpdatedAt(LocalDateTime.now());

        VerificationRequest saved = verificationRequestRepository.save(vr);
        historyRepository.save(new VerificationStatusHistory(saved, previous, req.getNewStatus(), reviewer.getUsername(), req.getReviewerNotes()));

        if (vr.getSubjectType() == ClaimEnums.SubjectType.SKILL_CLAIM) {
            skillClaimRepository.findById(vr.getSubjectId()).ifPresent(claim -> {
                claim.setVerificationStatus(req.getNewStatus());
                if (req.getNewStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                        || req.getNewStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED) {
                    claim.setLastVerifiedAt(LocalDateTime.now());
                    if (claim.getVerificationDepth() == null
                            || claim.getVerificationDepth() == ClaimEnums.VerificationDepth.SELF_CLAIMED) {
                        claim.setVerificationDepth(ClaimEnums.VerificationDepth.PEER_REVIEWED);
                    }
                    String note = (req.getReviewerNotes() != null && !req.getReviewerNotes().isBlank())
                            ? req.getReviewerNotes().trim()
                            : "Verified via " + vr.getIssuerName();
                    claim.setLastArtifactSummary(note.length() > 400 ? note.substring(0, 400) : note);
                }
                claim.setUpdatedAt(LocalDateTime.now());
                skillClaimRepository.save(claim);
            });
        }

        // Claims-before-memberships: only grant membership if reviewer is ADMIN or active member of that issuing org
        if ((req.getNewStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                || req.getNewStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED)
                && vr.getIssuerName() != null && vr.getEmployee().getUser() != null) {
            organizationRepository.findByNameIgnoreCase(vr.getIssuerName()).ifPresent(org -> {
                boolean reviewerAuthorizedForOrg = reviewer.getRole() == Role.ADMIN
                        || membershipRepository.existsByUserIdAndOrganizationIdAndActiveTrue(reviewer.getId(), org.getId());
                if (reviewerAuthorizedForOrg) {
                    User empUser = vr.getEmployee().getUser();
                    if (!membershipRepository.existsByUserIdAndOrganizationIdAndActiveTrue(empUser.getId(), org.getId())) {
                        membershipRepository.save(new Membership(empUser, org, Role.TRAINEE, LocalDate.now(), false));
                    }
                }
            });
        }

        auditService.log(vr.getEmployee().getId(), "VerificationRequest", saved.getId(), "REVIEW_VERIFICATION",
                "Transitioned verification from " + previous + " to " + req.getNewStatus());
        return toVerificationView(saved);
    }

    @Transactional
    public ClaimDtos.VerificationRequestView appealVerification(User user, Long requestId, ClaimDtos.AppealRequest req) {
        Trainee employee = resolveEmployeeForUser(user);
        VerificationRequest vr = verificationRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("VerificationRequest", requestId));
        if (!vr.getEmployee().getId().equals(employee.getId())) {
            throw new AccessDeniedException("You can only appeal your own verification requests");
        }
        ClaimEnums.VerificationStatus previous = vr.getStatus();
        if (previous != ClaimEnums.VerificationStatus.REJECTED
                && previous != ClaimEnums.VerificationStatus.DISPUTED
                && previous != ClaimEnums.VerificationStatus.EXPIRED) {
            throw new IllegalStateException("Only REJECTED, DISPUTED, or EXPIRED verification requests can be appealed");
        }
        vr.setStatus(ClaimEnums.VerificationStatus.APPEALED);
        vr.setAppealReason(req.getReason());
        vr.setUpdatedAt(LocalDateTime.now());
        VerificationRequest saved = verificationRequestRepository.save(vr);
        historyRepository.save(new VerificationStatusHistory(saved, previous, ClaimEnums.VerificationStatus.APPEALED, user.getUsername(), req.getReason()));
        if (vr.getSubjectType() == ClaimEnums.SubjectType.SKILL_CLAIM) {
            skillClaimRepository.findById(vr.getSubjectId()).ifPresent(claim -> {
                claim.setVerificationStatus(ClaimEnums.VerificationStatus.APPEALED);
                claim.setUpdatedAt(LocalDateTime.now());
                skillClaimRepository.save(claim);
            });
        }
        return toVerificationView(saved);
    }

    @Transactional(readOnly = true)
    public List<ClaimDtos.VerificationRequestView> getMyVerifications(User user) {
        Trainee employee = resolveEmployeeForUser(user);
        return verificationRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employee.getId()).stream()
                .map(this::toVerificationView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ClaimDtos.VerificationRequestView> getAllVerifications() {
        return getAllVerifications(null);
    }

    @Transactional(readOnly = true)
    public List<ClaimDtos.VerificationRequestView> getAllVerifications(User caller) {
        boolean isEmployerOnly = caller != null && (caller.getRole() == Role.EMPLOYER || caller.getRole() == Role.MANAGER);
        return verificationRequestRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(vr -> !isEmployerOnly || isVerificationVisibleToEmployer(caller, vr))
                .map(this::toVerificationView)
                .toList();
    }

    private boolean isVerificationVisibleToEmployer(User employer, VerificationRequest vr) {
        if (vr.getVisibilityChoice() != ClaimEnums.VisibilityState.EMPLOYER_VISIBLE) {
            return false;
        }
        List<Membership> memberships = membershipRepository.findByUserIdAndActiveTrue(employer.getId());
        boolean empInOrg = vr.getEmployee().getOrganization() != null
                && memberships.stream().anyMatch(m -> m.getOrganization().getId().equals(vr.getEmployee().getOrganization().getId()));
        boolean issuerMatchesOrg = vr.getIssuerName() != null
                && memberships.stream().anyMatch(m -> m.getOrganization().getName().equalsIgnoreCase(vr.getIssuerName().trim()));
        return empInOrg || issuerMatchesOrg;
    }

    private ClaimDtos.SkillClaimView toClaimView(SkillClaim claim) {
        return toClaimView(claim, false);
    }

    private ClaimDtos.SkillClaimView toClaimView(SkillClaim claim, boolean employerVisibleOnly) {
        List<ClaimDtos.EvidenceView> evidences = evidenceRepository.findBySkillClaimId(claim.getId()).stream()
                .filter(ev -> !employerVisibleOnly || ev.getVisibility() == ClaimEnums.VisibilityState.EMPLOYER_VISIBLE)
                .map(this::toEvidenceView)
                .toList();
        LocalDateTime now = LocalDateTime.now();
        return new ClaimDtos.SkillClaimView(
                claim.getId(),
                claim.getSkill().getId(),
                claim.getSkill().getName(),
                claim.getSkill().getNormalizedKey(),
                claim.getSource(),
                claim.getProficiency(),
                claim.getExtractionConfidence(),
                claim.getEvidenceQuote(),
                claim.getVisibility(),
                claim.getVerificationStatus(),
                claim.getModelName(),
                claim.getPromptVersion(),
                claim.getExtractedAt(),
                claim.isCorrectedByEmployee(),
                claim.isCitedInCompletedAssignment(),
                evidences,
                claim.resolveEffectiveDepth(),
                claim.computeFreshnessBand(now),
                claim.getLastVerifiedAt(),
                claim.computeDaysSinceVerified(now),
                claim.getLastArtifactSummary()
        );
    }

    private ClaimDtos.EvidenceView toEvidenceView(Evidence ev) {
        return new ClaimDtos.EvidenceView(
                ev.getId(),
                ev.getSkillClaim() != null ? ev.getSkillClaim().getId() : null,
                ev.getEvidenceType(),
                ev.getTitle(),
                ev.getUrlOrReference(),
                ev.getVisibility(),
                ev.getCreatedAt()
        );
    }

    private ClaimDtos.VerificationRequestView toVerificationView(VerificationRequest vr) {
        List<VerificationStatusHistory> history = historyRepository.findByVerificationRequestIdOrderByChangedAtAsc(vr.getId());
        return new ClaimDtos.VerificationRequestView(
                vr.getId(),
                vr.getEmployee().getId(),
                vr.getEmployee().getFirstName() + " " + vr.getEmployee().getLastName(),
                vr.getSubjectType(),
                vr.getSubjectId(),
                vr.getIssuerName(),
                vr.getIssuerContactEmail(),
                vr.getContactProvenance(),
                vr.getCertificateOrRefId(),
                vr.isConsentGiven(),
                vr.getVisibilityChoice(),
                vr.getStatus(),
                vr.getReviewerNotes(),
                vr.isConflictFlag(),
                vr.getConflictDetails(),
                vr.getExpiresAt(),
                vr.getAppealReason(),
                vr.getReviewedBy(),
                vr.getReviewedAt(),
                vr.getCreatedAt(),
                history
        );
    }

    public static String normalizeSkillKey(String name) {
        if (name == null) return "";
        return name.trim().toLowerCase().replaceAll("\\s+", " ");
    }
}
