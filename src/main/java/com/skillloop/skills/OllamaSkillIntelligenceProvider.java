package com.skillloop.skills;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.claims.SkillClaim;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

@Primary
@Service
public class OllamaSkillIntelligenceProvider implements SkillIntelligenceProvider {

    private static final Logger log = LoggerFactory.getLogger(OllamaSkillIntelligenceProvider.class);
    private static final String PROMPT_VERSION = "skillloop-finetuned-v1";
    private static final int MAX_CACHE_ENTRIES = 250;
    private static final long OFFLINE_BACKOFF_SECONDS = 30;

    static final String PROMPT_EXTRACT =
            "You are SkillLoop AI. Extract ONLY skills explicitly supported by the resume text. " +
            "Normalize abbreviations (e.g., K8s -> Kubernetes, PG -> PostgreSQL, JS -> JavaScript, React.js -> React). " +
            "Never invent skills. Return strict JSON: {\"claims\":[{\"skill\":\"string\",\"evidence_quote\":\"exact short quote\",\"confidence\":0.0-1.0}]}.";

    static final String PROMPT_JD =
            "You are SkillLoop AI. Parse job description text into structured skill requirements. " +
            "Only include skills explicitly mentioned in the text; if none are stated, return empty arrays. " +
            "Return strict JSON: {\"required\":[\"string\"],\"preferred\":[\"string\"],\"proficiency\":\"BEGINNER|INTERMEDIATE|ADVANCED\",\"experience_years\":0}.";

    static final String PROMPT_RANK =
            "You are SkillLoop AI. Given a user's target company, role query (which may use abbreviations like SDE, SWE, MLE, DA, BA, SRE), " +
            "and a numbered list of real open job titles, rank ONLY the genuinely relevant listing indices (best first). " +
            "Reject false substring matches (e.g., \"Oswestry\" for \"SWE\" or \"Training\" for \"AI\"). " +
            "Return strict JSON: {\"interpreted_intent\":\"string\",\"ranked_indices\":[0],\"rejected_reason\":\"short note or empty\"}.";

    static final String PROMPT_DIAGNOSE =
            "You are SkillLoop AI. Write a concise, evidence-grounded 2-sentence skill-gap diagnosis comparing employee claims " +
            "(with verification status and freshness) against required role skills. Distinguish verified HOT skills from UNVERIFIED or DORMANT skills. " +
            "Never claim an unverified skill is verified. Return strict JSON: {\"explanation\":\"string\"}.";

    private final GeminiSkillIntelligenceProvider fallback;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final boolean enabled;
    private final String ollamaUrl;
    private final String modelName;
    private final int timeoutSeconds;

    private final Map<String, ExtractionResult> extractCache = new ConcurrentHashMap<>();
    private final Map<String, RoleRequirements> jdCache = new ConcurrentHashMap<>();
    private final Map<String, RankedListings> rankCache = new ConcurrentHashMap<>();
    private final AtomicReference<Instant> offlineUntil = new AtomicReference<>(Instant.EPOCH);

    public OllamaSkillIntelligenceProvider(
            GeminiSkillIntelligenceProvider fallback,
            ObjectMapper objectMapper,
            @Value("${skillloop.ollama.enabled:true}") boolean enabled,
            @Value("${skillloop.ollama.url:http://localhost:11434/api/chat}") String ollamaUrl,
            @Value("${skillloop.ollama.model:skillloop}") String modelName,
            @Value("${skillloop.ollama.timeout-seconds:180}") int timeoutSeconds) {
        this.fallback = fallback;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.ollamaUrl = ollamaUrl != null ? ollamaUrl.trim() : "http://localhost:11434/api/chat";
        this.modelName = modelName != null && !modelName.isBlank() ? modelName.trim() : "skillloop";
        this.timeoutSeconds = Math.max(10, timeoutSeconds);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warmUpModelAsync() {
        if (!enabled) return;
        Thread t = new Thread(() -> {
            try {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("model", modelName);
                body.put("messages", List.of());
                body.put("keep_alive", "30m");
                body.put("options", Map.of("num_ctx", 2048));
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(ollamaUrl))
                        .timeout(Duration.ofSeconds(60))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                log.info("Ollama '{}' background warmup finished (HTTP {})", modelName, resp.statusCode());
            } catch (Exception ex) {
                log.debug("Ollama '{}' warmup skipped: {}", modelName, ex.getMessage());
            }
        }, "ollama-warmup");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public ExtractionResult extractFromResume(String text) {
        if (text == null || text.isBlank()) {
            return new ExtractionResult(List.of(), modelName, PROMPT_VERSION, LocalDateTime.now());
        }
        String hash = sha256("extract:" + text);
        ExtractionResult cached = extractCache.get(hash);
        if (cached != null) return cached;

        if (!isAvailable()) {
            return fallback.extractFromResume(text);
        }

        try {
            String trimmed = text.length() > 3500 ? text.substring(0, 3500) : text;
            JsonNode root = callOllamaJson("extract", PROMPT_EXTRACT, trimmed, 448);
            if (root != null && root.has("claims") && root.get("claims").isArray()) {
                String normResume = normalizeWs(text);
                List<ExtractedSkillFact> grounded = new ArrayList<>();
                Set<String> seen = new HashSet<>();

                for (JsonNode n : root.get("claims")) {
                    String skill = n.path("skill").asText("").trim();
                    String quote = n.path("evidence_quote").asText("").trim();
                    double conf = Math.max(0.0, Math.min(1.0, n.path("confidence").asDouble(0.85)));
                    if (skill.isEmpty() || quote.isEmpty()) continue;

                    if (normResume.contains(normalizeWs(quote)) && seen.add(skill.toLowerCase())) {
                        grounded.add(new ExtractedSkillFact(skill, quote, conf));
                    }
                }

                if (!grounded.isEmpty() || root.get("claims").isEmpty()) {
                    ExtractionResult res = new ExtractionResult(grounded, modelName, PROMPT_VERSION, LocalDateTime.now());
                    putBounded(extractCache, hash, res);
                    return res;
                }
            }
        } catch (Exception e) {
            log.warn("Ollama '{}' extractFromResume failed, using fallback: {}", modelName, e.getMessage());
        }
        return fallback.extractFromResume(text);
    }

    @Override
    public RoleRequirements parseRole(String jobDescription) {
        if (jobDescription == null || jobDescription.isBlank()) {
            return new RoleRequirements(List.of(), List.of(), "INTERMEDIATE", 0, modelName, PROMPT_VERSION);
        }
        String hash = sha256("jd:" + jobDescription);
        RoleRequirements cached = jdCache.get(hash);
        if (cached != null) return cached;

        if (!isAvailable()) {
            return fallback.parseRole(jobDescription);
        }

        try {
            String cleanedJd = trimJdForExtraction(jobDescription);
            JsonNode root = callOllamaJson("jd", PROMPT_JD, cleanedJd, 320);
            if (root != null && root.has("required") && root.get("required").isArray()) {
                List<String> req = readDistinctStringList(root.get("required"));
                List<String> pref = root.has("preferred") && root.get("preferred").isArray()
                        ? readDistinctStringList(root.get("preferred"))
                        : List.of();
                String prof = root.path("proficiency").asText("INTERMEDIATE").trim().toUpperCase();
                if (!Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED").contains(prof)) {
                    prof = "INTERMEDIATE";
                }
                int exp = Math.max(0, root.path("experience_years").asInt(0));
                RoleRequirements res = new RoleRequirements(req, pref, prof, exp, modelName, PROMPT_VERSION);
                putBounded(jdCache, hash, res);
                return res;
            }
        } catch (Exception e) {
            log.warn("Ollama '{}' parseRole failed, using fallback: {}", modelName, e.getMessage());
        }
        return fallback.parseRole(jobDescription);
    }

    @Override
    public Optional<RankedListings> rankJobListings(String company, String roleQuery, List<String> titles) {
        if (!isAvailable() || titles == null || titles.isEmpty() || roleQuery == null || roleQuery.isBlank()) {
            return Optional.empty();
        }
        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("Target Company: ").append(company != null ? company.trim() : "Target").append("\n");
        userPrompt.append("Role Query: ").append(roleQuery.trim()).append("\n");
        userPrompt.append("Open Listings:\n");
        for (int i = 0; i < titles.size(); i++) {
            userPrompt.append(i).append(". ").append(titles.get(i)).append("\n");
        }

        String hash = sha256("rank:" + userPrompt);
        RankedListings cached = rankCache.get(hash);
        if (cached != null) return Optional.of(cached);

        try {
            JsonNode root = callOllamaJson("rank", PROMPT_RANK, userPrompt.toString().trim(), 160);
            if (root != null && root.has("ranked_indices") && root.get("ranked_indices").isArray()) {
                List<Integer> valid = new ArrayList<>();
                Set<Integer> seen = new HashSet<>();
                for (JsonNode idxNode : root.get("ranked_indices")) {
                    if (idxNode.isInt() || idxNode.isNumber()) {
                        int idx = idxNode.asInt();
                        if (idx >= 0 && idx < titles.size() && seen.add(idx)) {
                            valid.add(idx);
                        }
                    }
                }
                RankedListings ranked = new RankedListings(
                        root.path("interpreted_intent").asText("").trim(),
                        valid,
                        root.path("rejected_reason").asText("").trim(),
                        modelName
                );
                putBounded(rankCache, hash, ranked);
                return Optional.of(ranked);
            }
        } catch (Exception e) {
            log.warn("Ollama '{}' rankJobListings failed, falling back to deterministic ranker: {}", modelName, e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public GapExplanation explainGap(List<SkillClaim> claims, RoleRequirements role) {
        if (!isAvailable()) {
            return fallback.explainGap(claims, role);
        }
        try {
            LocalDateTime now = LocalDateTime.now();
            StringBuilder sb = new StringBuilder("Employee Claims:\n");
            if (claims == null || claims.isEmpty()) {
                sb.append("- None\n");
            } else {
                for (SkillClaim c : claims) {
                    ClaimEnums.FreshnessBand band = c.computeFreshnessBand(now);
                    long days = c.computeDaysSinceVerified(now);
                    String statusStr = c.getVerificationStatus() != null ? c.getVerificationStatus().name() : "UNVERIFIED";
                    if (band == ClaimEnums.FreshnessBand.DORMANT) {
                        sb.append(String.format("- %s (%s, DORMANT - last verified %d days ago)\n",
                                c.getSkill().getName(), statusStr, days));
                    } else if (c.getVerificationStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                            || c.getVerificationStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED) {
                        sb.append(String.format("- %s (%s, %s)\n", c.getSkill().getName(), statusStr, band.name()));
                    } else {
                        sb.append(String.format("- %s (%s)\n", c.getSkill().getName(), statusStr));
                    }
                }
            }
            List<String> reqSkills = role != null && role.required() != null ? role.required() : List.of();
            sb.append("Required Role Skills: ").append(reqSkills.isEmpty() ? "None" : String.join(", ", reqSkills));

            JsonNode root = callOllamaJson("diagnose", PROMPT_DIAGNOSE, sb.toString(), 160);
            if (root != null) {
                String exp = root.path("explanation").asText("").trim();
                if (!exp.isEmpty()) {
                    return new GapExplanation(exp, modelName, PROMPT_VERSION);
                }
            }
        } catch (Exception e) {
            log.warn("Ollama '{}' explainGap failed, using fallback: {}", modelName, e.getMessage());
        }
        return fallback.explainGap(claims, role);
    }

    private boolean isAvailable() {
        return enabled && Instant.now().isAfter(offlineUntil.get());
    }

    private String trimJdForExtraction(String jd) {
        if (jd == null) return "";
        String cleaned = jd.trim();
        String[] footerMarkers = {
                "equal opportunity", "equal employment opportunity", "applicant privacy",
                "global applicant privacy", "reasonable accommodation", "we are an equal",
                "e-verify", "affirmative action", "accommodation for applicants"
        };
        String lower = cleaned.toLowerCase();
        int cutAt = cleaned.length();
        for (String marker : footerMarkers) {
            int idx = lower.indexOf(marker);
            if (idx > 400 && idx < cutAt) {
                cutAt = idx;
            }
        }
        cleaned = cleaned.substring(0, cutAt).trim();
        return cleaned.length() > 3000 ? cleaned.substring(0, 3000) : cleaned;
    }

    private JsonNode callOllamaJson(String task, String systemPrompt, String userPrompt, int maxTokens) throws Exception {
        long startNs = System.nanoTime();
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature", 0.1);
        options.put("num_ctx", 2048);
        options.put("num_predict", maxTokens);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", modelName);
        body.put("stream", false);
        body.put("think", false);
        body.put("format", "json");
        body.put("keep_alive", "30m");
        body.put("options", options);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ollamaUrl))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.net.ConnectException ex) {
            offlineUntil.set(Instant.now().plusSeconds(OFFLINE_BACKOFF_SECONDS));
            throw ex;
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            if (response.statusCode() == 404) {
                offlineUntil.set(Instant.now().plusSeconds(OFFLINE_BACKOFF_SECONDS));
            }
            throw new IllegalStateException("Ollama returned HTTP " + response.statusCode());
        }

        JsonNode wrapper = objectMapper.readTree(response.body());
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        long loadMs = wrapper.path("load_duration").asLong(0L) / 1_000_000L;
        int promptTok = wrapper.path("prompt_eval_count").asInt(0);
        int evalTok = wrapper.path("eval_count").asInt(0);
        long evalNs = wrapper.path("eval_duration").asLong(0L);
        double tokPerSec = evalNs > 0 ? (evalTok * 1_000_000_000.0 / evalNs) : 0.0;
        log.info("Ollama '{}' task={} total={}ms load={}ms prompt={}t gen={}t ({} tok/s)",
                modelName, task, elapsedMs, loadMs, promptTok, evalTok, String.format("%.1f", tokPerSec));

        String content = wrapper.path("message").path("content").asText("").trim();
        if (content.startsWith("```")) {
            content = content.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        if (content.isEmpty()) {
            throw new IllegalStateException("Ollama returned empty message content");
        }
        return objectMapper.readTree(content);
    }

    private List<String> readDistinctStringList(JsonNode arrayNode) {
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonNode n : arrayNode) {
            String val = n.asText("").trim();
            if (!val.isEmpty() && seen.add(val.toLowerCase())) {
                out.add(val);
            }
        }
        return out;
    }

    private String normalizeWs(String s) {
        return s == null ? "" : s.toLowerCase().trim().replaceAll("\\s+", " ");
    }

    private <V> void putBounded(Map<String, V> map, String key, V value) {
        if (map.size() >= MAX_CACHE_ENTRIES) {
            map.clear();
        }
        map.put(key, value);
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