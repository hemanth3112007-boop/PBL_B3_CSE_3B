package com.skillloop.defense;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillloop.audit.AuditService;
import com.skillloop.auth.User;
import com.skillloop.claims.ClaimAndVerificationService;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.claims.Evidence;
import com.skillloop.claims.EvidenceRepository;
import com.skillloop.claims.SkillClaim;
import com.skillloop.claims.SkillClaimRepository;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.skills.GeminiSkillIntelligenceProvider;
import com.skillloop.skills.Skill;
import com.skillloop.skills.SkillEnums;
import com.skillloop.skills.SkillRepository;
import com.skillloop.training.Trainee;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class DefenseGateService {

    public static final int PASS_THRESHOLD = 70;
    private static final String FALLBACK_PROVIDER = "deterministic-fault-injector-v1";

    private final DefenseSessionRepository sessionRepository;
    private final ClaimAndVerificationService claimService;
    private final SkillClaimRepository skillClaimRepository;
    private final SkillRepository skillRepository;
    private final EvidenceRepository evidenceRepository;
    private final GeminiSkillIntelligenceProvider geminiProvider;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public DefenseGateService(
            DefenseSessionRepository sessionRepository,
            ClaimAndVerificationService claimService,
            SkillClaimRepository skillClaimRepository,
            SkillRepository skillRepository,
            EvidenceRepository evidenceRepository,
            GeminiSkillIntelligenceProvider geminiProvider,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.claimService = claimService;
        this.skillClaimRepository = skillClaimRepository;
        this.skillRepository = skillRepository;
        this.evidenceRepository = evidenceRepository;
        this.geminiProvider = geminiProvider;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<DefenseDtos.DefenseSessionView> listMySessions(User user) {
        Trainee emp = claimService.resolveEmployeeForUser(user);
        return sessionRepository.findByEmployeeIdOrderByCreatedAtDesc(emp.getId()).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional
    public DefenseDtos.DefenseSessionView startSession(User user, DefenseDtos.StartDefenseRequest req) {
        Trainee emp = claimService.resolveEmployeeForUser(user);
        validateSafeUrl(req.getArtifactUrl());

        SkillClaim linkedClaim = null;
        if (req.getSkillClaimId() != null) {
            linkedClaim = skillClaimRepository.findById(req.getSkillClaimId())
                    .orElseThrow(() -> new ResourceNotFoundException("SkillClaim", req.getSkillClaimId()));
            if (!linkedClaim.getEmployee().getId().equals(emp.getId())) {
                throw new AccessDeniedException("You can only run a defense session for your own skill claims");
            }
        }

        String skillName = linkedClaim != null ? linkedClaim.getSkill().getName() : req.getSkillName().trim();
        String snippet = req.getArtifactSnippet().trim();
        if (snippet.length() < 20) {
            throw new IllegalArgumentException("Submit at least 20 characters of code, PR diff, or architecture context to defend");
        }

        GeneratedQuestions gen = generateAdversarialQuestions(skillName, req.getWorkTitle().trim(), snippet);

        DefenseSession session = new DefenseSession();
        session.setEmployee(emp);
        session.setSkillClaim(linkedClaim);
        session.setSkillName(skillName);
        session.setWorkTitle(req.getWorkTitle().trim());
        session.setArtifactSnippet(snippet.length() > 6000 ? snippet.substring(0, 6000) : snippet);
        session.setArtifactUrl(req.getArtifactUrl() != null && !req.getArtifactUrl().isBlank() ? req.getArtifactUrl().trim() : null);
        session.setAiAssistedDisclosure(req.isAiAssistedDisclosure());
        session.setStatus(DefenseSession.DefenseStatus.IN_PROGRESS);
        session.setQuestionsJson(writeJson(gen.questions()));
        session.setEvaluatorProvider(gen.provider());

        DefenseSession saved = sessionRepository.save(session);
        return toView(saved);
    }

    @Transactional
    public DefenseDtos.DefenseSessionView submitAnswers(User user, Long sessionId, DefenseDtos.SubmitAnswersRequest req) {
        Trainee emp = claimService.resolveEmployeeForUser(user);
        DefenseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("DefenseSession", sessionId));
        if (!session.getEmployee().getId().equals(emp.getId())) {
            throw new AccessDeniedException("You can only submit answers to your own private defense session");
        }
        if (session.getStatus() == DefenseSession.DefenseStatus.PROMOTED) {
            throw new IllegalStateException("Promoted defense sessions are immutable");
        }

        List<DefenseDtos.DefenseQuestion> questions = readQuestions(session.getQuestionsJson());
        Map<String, String> answerById = new HashMap<>();
        for (DefenseDtos.AnswerItem item : req.getAnswers()) {
            if (item.getQuestionId() != null && item.getAnswer() != null) {
                answerById.put(item.getQuestionId().trim(), item.getAnswer().trim());
            }
        }

        EvaluationOutcome outcome = evaluateAnswers(session.getSkillName(), session.getArtifactSnippet(), questions, answerById);

        session.setAnswersJson(writeJson(req.getAnswers()));
        session.setEvaluationJson(writeJson(outcome.feedback()));
        session.setComprehensionScore(outcome.overallScore());
        session.setSocraticFeedback(outcome.summary());
        session.setEvaluatorProvider(outcome.provider());
        session.setEvaluatedAt(LocalDateTime.now());
        session.setStatus(outcome.overallScore() >= PASS_THRESHOLD
                ? DefenseSession.DefenseStatus.PASSED
                : DefenseSession.DefenseStatus.NEEDS_STUDY);

        // NOTE: Strictly private — NEVER mutate SkillClaim verificationStatus and NEVER emit employer audit logs here!
        DefenseSession saved = sessionRepository.save(session);
        return toView(saved);
    }

    @Transactional
    public DefenseDtos.DefenseSessionView promotePassedSession(User user, Long sessionId) {
        Trainee emp = claimService.resolveEmployeeForUser(user);
        DefenseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("DefenseSession", sessionId));
        if (!session.getEmployee().getId().equals(emp.getId())) {
            throw new AccessDeniedException("You can only promote your own defense sessions");
        }
        if (session.getStatus() == DefenseSession.DefenseStatus.PROMOTED) {
            return toView(session);
        }
        if (session.getStatus() != DefenseSession.DefenseStatus.PASSED) {
            throw new IllegalStateException("Only a PASSED defense session can be promoted to employer-visible evidence");
        }

        SkillClaim claim = session.getSkillClaim();
        if (claim == null) {
            String key = ClaimAndVerificationService.normalizeSkillKey(session.getSkillName());
            Skill skill = skillRepository.findByNormalizedKeyIgnoreCase(key)
                    .or(() -> skillRepository.findByNameIgnoreCase(session.getSkillName()))
                    .orElseGet(() -> skillRepository.save(
                            new Skill(session.getSkillName(), SkillEnums.SkillCategory.TECHNICAL, "Skill defended via comprehension gate")
                    ));
            claim = skillClaimRepository.findByEmployeeIdAndSkillId(emp.getId(), skill.getId())
                    .orElseGet(() -> skillClaimRepository.save(new SkillClaim(
                            emp, skill, ClaimEnums.ClaimSource.SELF_REPORTED,
                            SkillEnums.ProficiencyLevel.INTERMEDIATE, ClaimEnums.VisibilityState.PRIVATE)));
            session.setSkillClaim(claim);
        }

        // Guardrail preserved: AI/defense gate NEVER auto-confirms SkillClaim; it attaches inspectable ASSESSMENT evidence for human review.
        String proofTitle = String.format("Defense-of-Work Passed (%d%%): %s [%s]",
                session.getComprehensionScore(), session.getWorkTitle(), session.getSkillName());
        if (proofTitle.length() > 195) proofTitle = proofTitle.substring(0, 195);

        String proofRef = session.getArtifactUrl() != null
                ? session.getArtifactUrl()
                : "Defended 3 fault-injection scenarios (" + session.getEvaluatorProvider() + "); awaiting human manager confirmation";

        Evidence ev = new Evidence(
                emp,
                claim,
                ClaimEnums.EvidenceType.ASSESSMENT,
                proofTitle,
                proofRef,
                ClaimEnums.VisibilityState.EMPLOYER_VISIBLE
        );
        Evidence savedEv = evidenceRepository.save(ev);

        session.setPromotedEvidenceId(savedEv.getId());
        session.setStatus(DefenseSession.DefenseStatus.PROMOTED);
        session.setPromotedAt(LocalDateTime.now());
        DefenseSession saved = sessionRepository.save(session);

        auditService.log(emp.getId(), "DefenseSession", saved.getId(), "PROMOTE_DEFENSE_PROOF",
                "Employee explicitly promoted passed Defense-of-Work proof (" + saved.getComprehensionScore()
                        + "%) for skill '" + saved.getSkillName() + "' (awaiting human verification)");
        return toView(saved);
    }

    private record GeneratedQuestions(List<DefenseDtos.DefenseQuestion> questions, String provider) {}
    private record EvaluationOutcome(int overallScore, List<DefenseDtos.QuestionFeedback> feedback, String summary, String provider) {}

    private GeneratedQuestions generateAdversarialQuestions(String skillName, String workTitle, String snippet) {
        String prompt = """
                You are a principal software engineer running a 15-minute Defense-of-Work comprehension check.
                Assume the candidate used an AI coding agent (e.g. Claude Code) to help write this work.
                Generate exactly 3 adversarial fault-injection / production failure questions to verify the human actually understands the system.
                Return strictly valid JSON:
                {"questions": [{"id": "Q1", "category": "FAILURE_MODE|CONCURRENCY|SECURITY", "injectedFault": "short fault scenario", "prompt": "question text", "expectedSignals": ["keyword1", "keyword2", "keyword3"]}]}
                Skill: """ + skillName + "\nWork Title: " + workTitle + "\nArtifact:\n"
                + snippet.substring(0, Math.min(snippet.length(), 3000));

        Optional<String> aiJson = geminiProvider.generateStructuredJson(prompt);
        if (aiJson.isPresent()) {
            try {
                JsonNode root = objectMapper.readTree(aiJson.get());
                List<DefenseDtos.DefenseQuestion> parsed = new ArrayList<>();
                int idx = 1;
                for (JsonNode q : root.path("questions")) {
                    String p = q.path("prompt").asText("").trim();
                    if (!p.isEmpty()) {
                        List<String> sigs = new ArrayList<>();
                        q.path("expectedSignals").forEach(s -> { if (!s.asText().isBlank()) sigs.add(s.asText().trim().toLowerCase()); });
                        parsed.add(new DefenseDtos.DefenseQuestion(
                                q.path("id").asText("Q" + idx),
                                q.path("category").asText("FAILURE_MODE"),
                                q.path("injectedFault").asText("Injected runtime fault"),
                                p,
                                sigs.isEmpty() ? List.of("root cause", "rollback", "validate") : sigs
                        ));
                        idx++;
                    }
                }
                if (parsed.size() >= 3) {
                    return new GeneratedQuestions(parsed.subList(0, 3), geminiProvider.getModelName());
                }
            } catch (Exception ignored) {
                // Fall back deterministically
            }
        }

        String lower = (skillName + " " + snippet).toLowerCase();
        List<DefenseDtos.DefenseQuestion> qs = new ArrayList<>();
        if (lower.contains("sql") || lower.contains("postgres") || lower.contains("database") || lower.contains("jpa")) {
            qs.add(new DefenseDtos.DefenseQuestion("Q1", "DATA_INTEGRITY",
                    "Concurrent writes update the same record under READ COMMITTED isolation.",
                    "In '" + workTitle + "', if two concurrent requests execute this " + skillName + " flow simultaneously, what race condition or anomaly occurs and how would you prevent it?",
                    List.of("transaction", "lock", "isolation", "race", "atomic", "constraint", "idempotent", "rollback")));
            qs.add(new DefenseDtos.DefenseQuestion("Q2", "PERFORMANCE_FAULT",
                    "Dataset grows 100x and p99 latency spikes to 4 seconds.",
                    "Where would an N+1 query, full table scan, or missing index show up in your " + skillName + " implementation, and how would you verify the fix?",
                    List.of("index", "explain", "query", "join", "lazy", "fetch", "scan", "latency", "batch")));
            qs.add(new DefenseDtos.DefenseQuestion("Q3", "SECURITY_BOUNDARY",
                    "A caller tampers with IDs or passes unexpected input to bypass tenant isolation.",
                    "How does your " + skillName + " logic guarantee authorization boundaries and prevent injection or cross-tenant data leakage?",
                    List.of("parameter", "tenant", "jwt", "authorize", "ownership", "validate", "scope", "boundary", "403")));
        } else if (lower.contains("react") || lower.contains("typescript") || lower.contains("frontend")) {
            qs.add(new DefenseDtos.DefenseQuestion("Q1", "STATE_RACE",
                    "A slow network response resolves out-of-order after the user switches filters.",
                    "In '" + workTitle + "', how would stale closures or out-of-order async responses corrupt UI state, and how would you guard against it?",
                    List.of("abort", "cleanup", "effect", "stale", "race", "cancel", "state", "dependency", "async")));
            qs.add(new DefenseDtos.DefenseQuestion("Q2", "FAILURE_RECOVERY",
                    "The backend returns HTTP 500 or partial payload during a critical mutation.",
                    "Walk through what happens to optimistic state, error boundaries, and user retries in your " + skillName + " component when the API fails mid-flight.",
                    List.of("rollback", "error", "retry", "catch", "optimistic", "fallback", "status", "toast", "boundary")));
            qs.add(new DefenseDtos.DefenseQuestion("Q3", "SECURITY_BOUNDARY",
                    "An untrusted URL or payload is rendered inside the component.",
                    "What client-side trust boundaries (XSS, unsafe URL schemes, token exposure) must never be violated in this " + skillName + " view?",
                    List.of("xss", "sanitize", "escape", "scheme", "token", "backend", "validate", "authorize", "403")));
        } else {
            qs.add(new DefenseDtos.DefenseQuestion("Q1", "FAILURE_MODE",
                    "Downstream dependency times out or fails halfway through execution.",
                    "In '" + workTitle + "', if a downstream call or database write fails halfway through this " + skillName + " flow, what inconsistent state could remain and how do you recover safely?",
                    List.of("rollback", "timeout", "retry", "idempotent", "transaction", "consistent", "exception", "fallback")));
            qs.add(new DefenseDtos.DefenseQuestion("Q2", "CONCURRENCY_SCALE",
                    "Traffic bursts 50x with duplicate or concurrent payloads.",
                    "Under 50 concurrent callers hitting your " + skillName + " logic, what bottleneck, memory leak, or race condition breaks first and how do you trace it?",
                    List.of("concurrent", "race", "lock", "pool", "latency", "cache", "bottleneck", "thread", "limit", "queue")));
            qs.add(new DefenseDtos.DefenseQuestion("Q3", "SECURITY_BOUNDARY",
                    "An AI-generated shortcut silently skipped an edge-case validation or access check.",
                    "Which invariant or authorization boundary in '" + workTitle + "' would cause the highest blast radius if broken, and how would you write a regression test to lock it down?",
                    List.of("invariant", "boundary", "authorize", "test", "assert", "validate", "403", "edge", "isolation")));
        }
        return new GeneratedQuestions(qs, FALLBACK_PROVIDER);
    }

    private EvaluationOutcome evaluateAnswers(
            String skillName, String snippet, List<DefenseDtos.DefenseQuestion> questions, Map<String, String> answerById) {
        List<DefenseDtos.QuestionFeedback> feedback = new ArrayList<>();
        List<String> causalWords = List.of("because", "causes", "prevents", "ensures", "avoid", "if", "when", "then", "by", "using", "so that");
        int sum = 0;

        for (DefenseDtos.DefenseQuestion q : questions) {
            String ans = answerById.getOrDefault(q.id(), "").trim();
            String lower = ans.toLowerCase();
            int words = ans.isBlank() ? 0 : ans.split("\\s+").length;

            int signalHits = 0;
            for (String sig : q.expectedSignals()) {
                if (lower.contains(sig.toLowerCase())) signalHits++;
            }
            boolean hasCausalReasoning = causalWords.stream().anyMatch(lower::contains);

            int score;
            if (words < 8) {
                score = Math.min(30, words * 4);
            } else {
                int lengthPoints = Math.min(35, words * 2);
                int signalPoints = Math.min(45, signalHits * 15);
                int reasoningPoints = hasCausalReasoning ? 20 : 5;
                score = Math.min(100, lengthPoints + signalPoints + reasoningPoints);
            }

            boolean passed = score >= PASS_THRESHOLD;
            String fb = passed
                    ? "Strong root-cause defense on " + q.category() + " (" + signalHits + " key failure-mode concepts addressed)."
                    : "Needs deeper tracing on " + q.category() + ": explicitly explain the failure mechanism and concrete mitigation (consider: "
                    + String.join(", ", q.expectedSignals().stream().limit(3).toList()) + ").";
            feedback.add(new DefenseDtos.QuestionFeedback(q.id(), score, passed, fb));
            sum += score;
        }

        int overall = questions.isEmpty() ? 0 : Math.round((float) sum / questions.size());
        String summary = overall >= PASS_THRESHOLD
                ? String.format("Passed Defense-of-Work (%d%%) for %s. You may now explicitly promote this transcript as employer-visible evidence for human manager review.", overall, skillName)
                : String.format("Private Socratic Note (%d%%): This attempt stays strictly private and invisible to employers. Revisit the flagged failure modes above before retrying.", overall);
        return new EvaluationOutcome(overall, feedback, summary, FALLBACK_PROVIDER);
    }

    private void validateSafeUrl(String url) {
        if (url == null || url.isBlank()) return;
        String lower = url.trim().toLowerCase();
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("vbscript:")
                || (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("/"))) {
            throw new IllegalArgumentException("Artifact URL must start with http://, https://, or /");
        }
    }

    private String writeJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); }
        catch (Exception e) { return "[]"; }
    }

    private List<DefenseDtos.DefenseQuestion> readQuestions(String json) {
        try { return json == null ? List.of() : objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return List.of(); }
    }

    private List<DefenseDtos.AnswerItem> readAnswers(String json) {
        try { return json == null ? List.of() : objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return List.of(); }
    }

    private List<DefenseDtos.QuestionFeedback> readFeedback(String json) {
        try { return json == null ? List.of() : objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return List.of(); }
    }

    private DefenseDtos.DefenseSessionView toView(DefenseSession s) {
        return new DefenseDtos.DefenseSessionView(
                s.getId(),
                s.getSkillClaim() != null ? s.getSkillClaim().getId() : null,
                s.getSkillName(),
                s.getWorkTitle(),
                s.getArtifactSnippet(),
                s.getArtifactUrl(),
                s.isAiAssistedDisclosure(),
                s.getStatus(),
                readQuestions(s.getQuestionsJson()),
                readAnswers(s.getAnswersJson()),
                readFeedback(s.getEvaluationJson()),
                s.getComprehensionScore(),
                s.getSocraticFeedback(),
                s.getEvaluatorProvider(),
                s.getPromotedEvidenceId(),
                s.getStatus() == DefenseSession.DefenseStatus.PROMOTED,
                s.getCreatedAt(),
                s.getEvaluatedAt(),
                s.getPromotedAt()
        );
    }
}