package com.skillloop.skills;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillloop.claims.SkillClaim;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Primary
@Service
public class GeminiSkillIntelligenceProvider implements SkillIntelligenceProvider {

    private static final Logger log = LoggerFactory.getLogger(GeminiSkillIntelligenceProvider.class);
    private static final String MODEL_NAME = "gemini-flash-lite-latest";
    private static final String PROMPT_VERSION = "v1-structured-2026-12";

    private final HeuristicSkillIntelligenceProvider fallback;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String apiKey;
    private final Map<String, ExtractionResult> extractionCache = new ConcurrentHashMap<>();

    public GeminiSkillIntelligenceProvider(
            HeuristicSkillIntelligenceProvider fallback,
            ObjectMapper objectMapper,
            @Value("${skillloop.gemini.api-key:}") String configuredKey) {
        this.fallback = fallback;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        String envKey = System.getenv("GEMINI_API_KEY");
        this.apiKey = (configuredKey != null && !configuredKey.isBlank()) ? configuredKey.trim()
                : (envKey != null && !envKey.isBlank() && !envKey.equals("MY_GEMINI_API_KEY")) ? envKey.trim() : "";
    }

    @Override
    public ExtractionResult extractFromResume(String text) {
        if (text == null || text.isBlank()) {
            return new ExtractionResult(List.of(), MODEL_NAME, PROMPT_VERSION, LocalDateTime.now());
        }
        String hash = sha256(text);
        ExtractionResult cached = extractionCache.get(hash);
        if (cached != null) return cached;

        if (apiKey.isBlank()) {
            return fallback.extractFromResume(text);
        }

        try {
            String prompt = """
                    Extract technical and professional skills from the following resume text.
                    Return strictly valid JSON: {"claims": [{"skill": "string", "evidence_quote": "short quote from text", "confidence": 0.0-1.0}]}.
                    Resume text:
                    """ + text.substring(0, Math.min(text.length(), 8000));

            String jsonText = callGeminiJson(prompt);
            JsonNode root = objectMapper.readTree(jsonText);
            List<ExtractedSkillFact> facts = new ArrayList<>();
            if (root.has("claims") && root.get("claims").isArray()) {
                for (JsonNode n : root.get("claims")) {
                    String sk = n.path("skill").asText("").trim();
                    String quote = n.path("evidence_quote").asText("").trim();
                    double conf = n.path("confidence").asDouble(0.8);
                    if (!sk.isEmpty()) {
                        facts.add(new ExtractedSkillFact(sk, quote, Math.max(0.0, Math.min(1.0, conf))));
                    }
                }
            }
            if (!facts.isEmpty()) {
                ExtractionResult res = new ExtractionResult(facts, MODEL_NAME, PROMPT_VERSION, LocalDateTime.now());
                if (extractionCache.size() >= 500) {
                    extractionCache.clear();
                }
                extractionCache.put(hash, res);
                return res;
            }
        } catch (Exception e) {
            log.warn("Gemini extractFromResume failed, falling back to heuristic: {}", e.getMessage());
        }
        return fallback.extractFromResume(text);
    }

    @Override
    public RoleRequirements parseRole(String jobDescription) {
        if (apiKey.isBlank() || jobDescription == null || jobDescription.isBlank()) {
            return fallback.parseRole(jobDescription);
        }
        try {
            String prompt = """
                    Parse the following job description into structured skill requirements.
                    Return strictly valid JSON: {"required": ["skill"], "preferred": ["skill"], "proficiency": "BEGINNER|INTERMEDIATE|ADVANCED", "experience_years": 0}.
                    Job description:
                    """ + jobDescription.substring(0, Math.min(jobDescription.length(), 8000));

            String jsonText = callGeminiJson(prompt);
            JsonNode root = objectMapper.readTree(jsonText);
            List<String> req = new ArrayList<>();
            List<String> pref = new ArrayList<>();
            root.path("required").forEach(n -> { if (!n.asText().isBlank()) req.add(n.asText().trim()); });
            root.path("preferred").forEach(n -> { if (!n.asText().isBlank()) pref.add(n.asText().trim()); });
            String prof = root.path("proficiency").asText("INTERMEDIATE");
            int exp = root.path("experience_years").asInt(0);
            if (!req.isEmpty()) {
                return new RoleRequirements(req, pref, prof, exp, MODEL_NAME, PROMPT_VERSION);
            }
        } catch (Exception e) {
            log.warn("Gemini parseRole failed, falling back to heuristic: {}", e.getMessage());
        }
        return fallback.parseRole(jobDescription);
    }

    @Override
    public GapExplanation explainGap(List<SkillClaim> claims, RoleRequirements role) {
        if (apiKey.isBlank()) {
            return fallback.explainGap(claims, role);
        }
        try {
            String claimList = claims.stream()
                    .map(c -> c.getSkill().getName() + " (" + c.getVerificationStatus() + ")")
                    .reduce((a, b) -> a + ", " + b).orElse("none");
            String reqList = String.join(", ", role.required());
            String prompt = String.format(
                    "Provide a concise, evidence-grounded 2-sentence skill gap explanation. Employee claims: [%s]. Required role skills: [%s]. Return JSON: {\"explanation\": \"...\"}.",
                    claimList, reqList
            );
            String jsonText = callGeminiJson(prompt);
            JsonNode root = objectMapper.readTree(jsonText);
            String exp = root.path("explanation").asText("").trim();
            if (!exp.isEmpty()) {
                return new GapExplanation(exp, MODEL_NAME, PROMPT_VERSION);
            }
        } catch (Exception e) {
            log.warn("Gemini explainGap failed, falling back to heuristic: {}", e.getMessage());
        }
        return fallback.explainGap(claims, role);
    }

    public Optional<String> generateStructuredJson(String prompt) {
        if (apiKey.isBlank() || prompt == null || prompt.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(callGeminiJson(prompt));
        } catch (Exception e) {
            log.warn("Gemini structured JSON call failed, caller will use fallback: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public String getModelName() {
        return MODEL_NAME;
    }

    private String callGeminiJson(String prompt) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL_NAME + ":generateContent";
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0.1)
        );
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Gemini API status " + response.statusCode());
        }
        JsonNode root = objectMapper.readTree(response.body());
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new IllegalStateException("Gemini API returned no candidates");
        }
        JsonNode parts = candidates.get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            throw new IllegalStateException("Gemini API returned empty content parts");
        }
        return parts.get(0).path("text").asText();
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
