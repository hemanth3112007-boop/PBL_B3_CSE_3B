package com.skillloop.exploration;

import com.skillloop.auth.User;
import com.skillloop.claims.ClaimAndVerificationService;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.claims.SkillClaim;
import com.skillloop.claims.SkillClaimRepository;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.skills.SkillIntelligenceProvider;
import com.skillloop.training.Trainee;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PrivateExplorationService {

    private final TargetRoleRepository targetRoleRepository;
    private final PrivateExplorationRepository explorationRepository;
    private final SkillClaimRepository skillClaimRepository;
    private final ClaimAndVerificationService claimService;
    private final SkillIntelligenceProvider skillIntelligenceProvider;

    public PrivateExplorationService(
            TargetRoleRepository targetRoleRepository,
            PrivateExplorationRepository explorationRepository,
            SkillClaimRepository skillClaimRepository,
            ClaimAndVerificationService claimService,
            SkillIntelligenceProvider skillIntelligenceProvider) {
        this.targetRoleRepository = targetRoleRepository;
        this.explorationRepository = explorationRepository;
        this.skillClaimRepository = skillClaimRepository;
        this.claimService = claimService;
        this.skillIntelligenceProvider = skillIntelligenceProvider;
    }

    @Transactional
    public ExplorationDtos.TargetRoleView createTargetRole(User user, ExplorationDtos.CreateTargetRoleRequest req) {
        Trainee employee = claimService.resolveEmployeeForUser(user);
        TargetRole role = new TargetRole();
        role.setEmployee(employee);
        role.setCompanyName(req.getCompanyName().trim());
        role.setRoleTitle(req.getRoleTitle().trim());
        String rawJd = req.getJobDescriptionText();
        role.setJobDescriptionText(truncate(rawJd, 4000));

        List<String> required = req.getRequiredSkills();
        List<String> preferred = req.getPreferredSkills();
        if ((required == null || required.isEmpty()) && rawJd != null && !rawJd.isBlank()) {
            SkillIntelligenceProvider.RoleRequirements parsed = skillIntelligenceProvider.parseRole(rawJd);
            required = parsed.required();
            if (preferred == null || preferred.isEmpty()) {
                preferred = parsed.preferred();
            }
        }
        if (required == null) required = List.of();
        if (preferred == null) preferred = List.of();

        role.setRequiredSkillsCsv(truncate(String.join(", ", required), 1000));
        role.setPreferredSkillsCsv(truncate(String.join(", ", preferred), 1000));
        role.setSourceUrl(truncate(req.getSourceUrl(), 500));
        role.setRetrievedAt(LocalDateTime.now());

        TargetRole saved = targetRoleRepository.save(role);
        return toTargetRoleView(saved);
    }

    public List<ExplorationDtos.TargetRoleView> getMyTargetRoles(User user) {
        Trainee employee = claimService.resolveEmployeeForUser(user);
        return targetRoleRepository.findByEmployeeIdOrderByCreatedAtDesc(employee.getId()).stream()
                .map(this::toTargetRoleView)
                .toList();
    }

    @Transactional
    public ExplorationDtos.PrivateExplorationView analyzeTargetRole(User user, Long targetRoleId) {
        Trainee employee = claimService.resolveEmployeeForUser(user);
        TargetRole role = targetRoleRepository.findById(targetRoleId)
                .orElseThrow(() -> new ResourceNotFoundException("TargetRole", targetRoleId));
        if (!role.getEmployee().getId().equals(employee.getId())) {
            throw new AccessDeniedException("You can only analyze your own target roles");
        }

        List<SkillClaim> claims = skillClaimRepository.findByEmployeeId(employee.getId()).stream()
                .filter(c -> c.getVisibility() != ClaimEnums.VisibilityState.WITHDRAWN)
                .toList();

        Map<String, SkillClaim> claimsByKey = new HashMap<>();
        for (SkillClaim c : claims) {
            claimsByKey.put(c.getSkill().getNormalizedKey().toLowerCase(), c);
            claimsByKey.put(c.getSkill().getName().toLowerCase(), c);
        }

        List<String> required = splitCsv(role.getRequiredSkillsCsv());
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<String> uncertain = new ArrayList<>();

        LocalDateTime now = LocalDateTime.now();
        for (String reqSkill : required) {
            String key = ClaimAndVerificationService.normalizeSkillKey(reqSkill);
            SkillClaim claim = claimsByKey.getOrDefault(key, claimsByKey.get(reqSkill.toLowerCase()));
            if (claim == null) {
                missing.add(reqSkill);
            } else if (claim.getVerificationStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                    || claim.getVerificationStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED) {
                if (claim.computeFreshnessBand(now) == ClaimEnums.FreshnessBand.DORMANT) {
                    uncertain.add(reqSkill + " (dormant)");
                }
                matched.add(reqSkill);
            } else {
                // Self-reported or unverified claims are marked as uncertain/self-reported rather than blindly verified
                uncertain.add(reqSkill + " (unverified)");
                matched.add(reqSkill);
            }
        }

        int totalReq = required.size();
        double readiness = totalReq == 0 ? 100.0 : Math.round((matched.size() * 1000.0) / totalReq) / 10.0;
        String formula = String.format("(matched_claims / total_required) * 100 = (%d / %d) * 100 = %.1f%%",
                matched.size(), totalReq, readiness);

        SkillIntelligenceProvider.RoleRequirements roleReq = new SkillIntelligenceProvider.RoleRequirements(
                required, splitCsv(role.getPreferredSkillsCsv()), "INTERMEDIATE", 0, "rule-based", "1.0"
        );
        String aiNote = skillIntelligenceProvider.explainGap(claims, roleReq).explanation();
        String explanation = String.format(
                "Compared %d active skill claims against %d required skills for %s at %s. %d matched (%d unverified/self-reported), %d missing. %s",
                claims.size(), totalReq, role.getRoleTitle(), role.getCompanyName(),
                matched.size(), uncertain.size(), missing.size(), aiNote
        );

        PrivateExploration exploration = new PrivateExploration();
        exploration.setEmployee(employee);
        exploration.setTargetRole(role);
        exploration.setMatchedSkillsCsv(String.join(", ", matched));
        exploration.setMissingSkillsCsv(String.join(", ", missing));
        exploration.setUncertainSkillsCsv(String.join(", ", uncertain));
        exploration.setReadinessPercentage(readiness);
        exploration.setReadinessFormula(formula);
        exploration.setExplanation(explanation);
        exploration.setInputVersionHash(computeInputHash(claims, role));
        exploration.setLastRunAt(LocalDateTime.now());

        PrivateExploration saved = explorationRepository.save(exploration);
        return toExplorationView(saved, claims);
    }

    public List<ExplorationDtos.PrivateExplorationView> getMyExplorations(User user) {
        Trainee employee = claimService.resolveEmployeeForUser(user);
        List<SkillClaim> currentClaims = skillClaimRepository.findByEmployeeId(employee.getId()).stream()
                .filter(c -> c.getVisibility() != ClaimEnums.VisibilityState.WITHDRAWN)
                .toList();
        return explorationRepository.findByEmployeeIdOrderByLastRunAtDesc(employee.getId()).stream()
                .map(exp -> toExplorationView(exp, currentClaims))
                .toList();
    }

    private String computeInputHash(List<SkillClaim> claims, TargetRole role) {
        String claimsSig = claims.stream()
                .map(c -> c.getSkill().getNormalizedKey() + ":" + c.getProficiency() + ":" + c.getVerificationStatus() + ":" + c.getUpdatedAt())
                .sorted()
                .collect(Collectors.joining("|"));
        String raw = claimsSig + "##" + role.getRequiredSkillsCsv() + "##" + role.getPreferredSkillsCsv();
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (Exception e) {
            return Integer.toHexString(raw.hashCode());
        }
    }

    private ExplorationDtos.TargetRoleView toTargetRoleView(TargetRole r) {
        boolean sourceStale = r.getRetrievedAt() != null && r.getRetrievedAt().isBefore(LocalDateTime.now().minusDays(30));
        return new ExplorationDtos.TargetRoleView(
                r.getId(),
                r.getCompanyName(),
                r.getRoleTitle(),
                r.getJobDescriptionText(),
                splitCsv(r.getRequiredSkillsCsv()),
                splitCsv(r.getPreferredSkillsCsv()),
                r.getSourceUrl(),
                r.getRetrievedAt(),
                sourceStale,
                r.getCreatedAt()
        );
    }

    private ExplorationDtos.PrivateExplorationView toExplorationView(PrivateExploration exp, List<SkillClaim> currentClaims) {
        String currentHash = computeInputHash(currentClaims, exp.getTargetRole());
        boolean stale = !Objects.equals(currentHash, exp.getInputVersionHash());
        return new ExplorationDtos.PrivateExplorationView(
                exp.getId(),
                exp.getTargetRole().getId(),
                exp.getTargetRole().getCompanyName(),
                exp.getTargetRole().getRoleTitle(),
                splitCsv(exp.getMatchedSkillsCsv()),
                splitCsv(exp.getMissingSkillsCsv()),
                splitCsv(exp.getUncertainSkillsCsv()),
                exp.getReadinessPercentage(),
                exp.getReadinessFormula(),
                exp.getExplanation(),
                stale,
                exp.getLastRunAt()
        );
    }

    private String truncate(String val, int maxLen) {
        if (val == null || val.length() <= maxLen) return val;
        return val.substring(0, maxLen);
    }

    private List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
