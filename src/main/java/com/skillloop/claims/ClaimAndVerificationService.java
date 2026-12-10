package com.skillloop.claims;

import com.skillloop.audit.AuditService;
import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.org.Membership;
import com.skillloop.org.MembershipRepository;
import com.skillloop.org.Organization;
import com.skillloop.org.OrganizationRepository;
import com.skillloop.skills.Skill;
import com.skillloop.skills.SkillEnums;
import com.skillloop.skills.SkillRepository;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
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

    public ClaimAndVerificationService(
            SkillClaimRepository skillClaimRepository,
            EvidenceRepository evidenceRepository,
            VerificationRequestRepository verificationRequestRepository,
            VerificationStatusHistoryRepository historyRepository,
            SkillRepository skillRepository,
            TraineeRepository traineeRepository,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            AuditService auditService) {
        this.skillClaimRepository = skillClaimRepository;
        this.evidenceRepository = evidenceRepository;
        this.verificationRequestRepository = verificationRequestRepository;
        this.historyRepository = historyRepository;
        this.skillRepository = skillRepository;
        this.traineeRepository = traineeRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.auditService = auditService;
    }

    public Trainee resolveEmployeeForUser(User user) {
        return traineeRepository.findByUserId(user.getId())
                .or(() -> traineeRepository.findByEmail(user.getEmail()))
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
                .map(this::toClaimView)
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

        SkillClaim claim = skillClaimRepository.findByEmployeeIdAndSkillId(employee.getId(), skill.getId())
                .orElseGet(() -> new SkillClaim(employee, skill, req.getSource(), req.getProficiency(), req.getVisibility()));

        if (req.getProficiency() != null) claim.setProficiency(req.getProficiency());
        if (req.getEvidenceQuote() != null) claim.setEvidenceQuote(req.getEvidenceQuote());
        if (req.getVisibility() != null) {
            if (req.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN && claim.isCitedInCompletedAssignment()) {
                throw new IllegalStateException("Cannot withdraw visibility of a claim cited in a completed assignment");
            }
            claim.setVisibility(req.getVisibility());
        }
        claim.setCorrectedByEmployee(true);
        claim.setUpdatedAt(LocalDateTime.now());
        SkillClaim saved = skillClaimRepository.save(claim);
        return toClaimView(saved);
    }

    @Transactional
    public ClaimDtos.SkillClaimView updateClaim(User user, Long claimId, ClaimDtos.UpdateClaimRequest req) {
        Trainee employee = resolveEmployeeForUser(user);
        SkillClaim claim = skillClaimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", claimId));
        if (!claim.getEmployee().getId().equals(employee.getId())) {
            throw new IllegalArgumentException("You can only edit your own skill claims");
        }
        if (req.getProficiency() != null) claim.setProficiency(req.getProficiency());
        if (req.getEvidenceQuote() != null) claim.setEvidenceQuote(req.getEvidenceQuote());
        if (req.getVisibility() != null) {
            if (req.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN && claim.isCitedInCompletedAssignment()) {
                throw new IllegalStateException("Cannot withdraw visibility of a claim cited in a completed assignment");
            }
            claim.setVisibility(req.getVisibility());
            if (req.getVisibility() == ClaimEnums.VisibilityState.WITHDRAWN) {
                claim.setWithdrawnAt(LocalDateTime.now());
            }
        }
        claim.setCorrectedByEmployee(true);
        claim.setUpdatedAt(LocalDateTime.now());
        return toClaimView(skillClaimRepository.save(claim));
    }

    @Transactional
    public ClaimDtos.SkillClaimView submitClaimToEmployer(User user, Long claimId) {
        Trainee employee = resolveEmployeeForUser(user);
        SkillClaim claim = skillClaimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", claimId));
        if (!claim.getEmployee().getId().equals(employee.getId())) {
            throw new IllegalArgumentException("You can only submit your own skill claims");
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
            throw new IllegalArgumentException("You can only withdraw your own skill claims");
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
            if (skillOpt.isEmpty()) continue; // Guardrail: model output never creates Skill rows directly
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
        if (req.getSkillClaimId() != null) {
            claim = skillClaimRepository.findById(req.getSkillClaimId())
                    .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", req.getSkillClaimId()));
            if (!claim.getEmployee().getId().equals(employee.getId())) {
                throw new IllegalArgumentException("You can only attach evidence to your own claims");
            }
        }
        Evidence ev = new Evidence(employee, claim, req.getEvidenceType(), req.getTitle(), req.getUrlOrReference(), req.getVisibility());
        Evidence saved = evidenceRepository.save(ev);
        return toEvidenceView(saved);
    }

    @Transactional
    public ClaimDtos.VerificationRequestView createVerificationRequest(User user, ClaimDtos.CreateVerificationRequest req) {
        Trainee employee = resolveEmployeeForUser(user);
        VerificationRequest vr = new VerificationRequest();
        vr.setEmployee(employee);
        vr.setSubjectType(req.getSubjectType());
        vr.setSubjectId(req.getSubjectId());
        vr.setIssuerName(req.getIssuerName());
        vr.setIssuerContactEmail(req.getIssuerContactEmail());
        vr.setContactProvenance(req.getContactProvenance() != null ? req.getContactProvenance() : ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED);
        vr.setCertificateOrRefId(req.getCertificateOrRefId());
        vr.setConsentGiven(req.isConsentGiven());
        vr.setVisibilityChoice(req.getVisibilityChoice() != null ? req.getVisibilityChoice() : ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);
        vr.setStatus(ClaimEnums.VerificationStatus.PENDING);

        VerificationRequest saved = verificationRequestRepository.save(vr);
        historyRepository.save(new VerificationStatusHistory(saved, null, ClaimEnums.VerificationStatus.PENDING, user.getUsername(), "Initial submission"));

        if (req.getSubjectType() == ClaimEnums.SubjectType.SKILL_CLAIM) {
            skillClaimRepository.findById(req.getSubjectId()).ifPresent(claim -> {
                claim.setVerificationStatus(ClaimEnums.VerificationStatus.PENDING);
                if (req.getVisibilityChoice() != null) {
                    claim.setVisibility(req.getVisibilityChoice());
                }
                claim.setUpdatedAt(LocalDateTime.now());
                skillClaimRepository.save(claim);
            });
        }
        return toVerificationView(saved);
    }

    @Transactional
    public ClaimDtos.VerificationRequestView reviewVerificationRequest(User reviewer, Long requestId, ClaimDtos.ReviewVerificationRequest req) {
        // Guardrail: AI must never be able to mark a claim verified
        if (req.isInitiatedByAi()) {
            throw new IllegalStateException("AI cannot mark a claim or verification request as verified");
        }

        VerificationRequest vr = verificationRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("VerificationRequest", requestId));

        // Guardrail: Claimant-supplied contact email cannot reach INDEPENDENTLY_CORROBORATED
        if (req.getNewStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED
                && vr.getContactProvenance() == ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED) {
            throw new IllegalArgumentException("Contact supplied only by claimant cannot reach INDEPENDENTLY_CORROBORATED");
        }

        ClaimEnums.VerificationStatus previous = vr.getStatus();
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
                claim.setUpdatedAt(LocalDateTime.now());
                skillClaimRepository.save(claim);
            });
        }

        // Claims-before-memberships: if confirmed by an organization on the platform, grant membership if absent
        if ((req.getNewStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                || req.getNewStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED)
                && vr.getIssuerName() != null && vr.getEmployee().getUser() != null) {
            organizationRepository.findByNameIgnoreCase(vr.getIssuerName()).ifPresent(org -> {
                User empUser = vr.getEmployee().getUser();
                if (!membershipRepository.existsByUserIdAndOrganizationIdAndActiveTrue(empUser.getId(), org.getId())) {
                    membershipRepository.save(new Membership(empUser, org, Role.TRAINEE, LocalDate.now(), false));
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
            throw new IllegalArgumentException("You can only appeal your own verification requests");
        }
        ClaimEnums.VerificationStatus previous = vr.getStatus();
        vr.setStatus(ClaimEnums.VerificationStatus.APPEALED);
        vr.setAppealReason(req.getReason());
        vr.setUpdatedAt(LocalDateTime.now());
        VerificationRequest saved = verificationRequestRepository.save(vr);
        historyRepository.save(new VerificationStatusHistory(saved, previous, ClaimEnums.VerificationStatus.APPEALED, user.getUsername(), req.getReason()));
        return toVerificationView(saved);
    }

    public List<ClaimDtos.VerificationRequestView> getMyVerifications(User user) {
        Trainee employee = resolveEmployeeForUser(user);
        return verificationRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employee.getId()).stream()
                .map(this::toVerificationView)
                .toList();
    }

    public List<ClaimDtos.VerificationRequestView> getAllVerifications() {
        return verificationRequestRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toVerificationView)
                .toList();
    }

    private ClaimDtos.SkillClaimView toClaimView(SkillClaim claim) {
        List<ClaimDtos.EvidenceView> evidences = evidenceRepository.findBySkillClaimId(claim.getId()).stream()
                .map(this::toEvidenceView)
                .toList();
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
                evidences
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
        return name.trim().toLowerCase().replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }
}
