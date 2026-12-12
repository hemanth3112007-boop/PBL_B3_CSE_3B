package com.skillloop.skills;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class CompanyRoleIntelService {

    private static final Logger log = LoggerFactory.getLogger(CompanyRoleIntelService.class);
    private static final long CACHE_TTL_SECONDS = 900; // 15 minutes
    private static final int MAX_CACHE_ENTRIES = 200;

    private static final Map<String, List<String>> ROLE_SYNONYMS = Map.ofEntries(
            Map.entry("sde", List.of("software", "engineer", "developer", "backend", "fullstack", "systems", "infrastructure")),
            Map.entry("swe", List.of("software", "engineer", "developer", "backend", "fullstack", "systems")),
            Map.entry("sde1", List.of("software", "engineer", "developer", "backend")),
            Map.entry("sde2", List.of("software", "engineer", "senior", "backend")),
            Map.entry("ml", List.of("machine learning", "ai", "research", "deep learning", "nlp", "scientist")),
            Map.entry("mle", List.of("machine learning", "ai", "research", "engineer", "inference")),
            Map.entry("ai", List.of("ai", "machine learning", "research", "llm", "engineer")),
            Map.entry("ds", List.of("data scientist", "data science", "machine learning", "analytics")),
            Map.entry("da", List.of("data analyst", "analytics", "business intelligence", "data")),
            Map.entry("fe", List.of("frontend", "front-end", "ui", "react", "web")),
            Map.entry("be", List.of("backend", "back-end", "distributed", "api", "systems")),
            Map.entry("sre", List.of("site reliability", "reliability", "devops", "infrastructure", "platform", "cloud")),
            Map.entry("devops", List.of("devops", "infrastructure", "cloud", "platform", "reliability")),
            Map.entry("pm", List.of("product manager", "product"))
    );

    private record CachedIntel(CompanyRoleIntelResult result, Instant cachedAt) {}

    private final AiSkillExtractionService aiExtractionService;
    private final JobRequirementRepository jobRequirementRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, CachedIntel> cache = new ConcurrentHashMap<>();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public CompanyRoleIntelService(
            AiSkillExtractionService aiExtractionService,
            JobRequirementRepository jobRequirementRepository) {
        this.aiExtractionService = aiExtractionService;
        this.jobRequirementRepository = jobRequirementRepository;
    }

    public record CompanyRoleIntelResult(
            String company,
            String role,
            String sourceType,
            String sourceUrl,
            String fetchedSummary,
            List<String> requiredSkills,
            String jobDescriptionText
    ) {}

    public CompanyRoleIntelResult fetchCompanyRoleRequirements(String company, String role) {
        String cleanCompany = company == null ? "" : company.trim();
        String cleanRole = role == null ? "" : role.trim();
        String cacheKey = (cleanCompany + "|" + cleanRole).toLowerCase();

        CachedIntel cached = cache.get(cacheKey);
        if (cached != null && Instant.now().minusSeconds(CACHE_TTL_SECONDS).isBefore(cached.cachedAt())) {
            return cached.result();
        }

        CompanyRoleIntelResult result = resolveLiveOrFallback(cleanCompany, cleanRole);
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            cache.clear();
        }
        cache.put(cacheKey, new CachedIntel(result, Instant.now()));
        return result;
    }

    private CompanyRoleIntelResult resolveLiveOrFallback(String cleanCompany, String cleanRole) {
        List<String> slugs = buildCompanySlugs(cleanCompany);
        List<String> searchTerms = expandRoleTerms(cleanRole);

        // 1. Live Greenhouse public boards API (Anthropic, Stripe, Databricks, Airbnb, Cloudflare, Coinbase, etc.)
        for (String slug : slugs) {
            CompanyRoleIntelResult gh = tryGreenhouse(cleanCompany, cleanRole, slug, searchTerms);
            if (gh != null) return gh;
        }

        // 2. Live Ashby public job board API (OpenAI, Notion, Ramp, Linear, Vercel, Perplexity, Cohere, etc.)
        for (String slug : slugs) {
            CompanyRoleIntelResult ashby = tryAshby(cleanCompany, cleanRole, slug, searchTerms);
            if (ashby != null) return ashby;
        }

        // 3. Live Lever public postings API
        for (String slug : slugs) {
            CompanyRoleIntelResult lever = tryLever(cleanCompany, cleanRole, slug, searchTerms);
            if (lever != null) return lever;
        }

        // 4. Local Employer JobRequirement database
        List<JobRequirement> dbJobs = jobRequirementRepository.findByCompanyIgnoreCase(cleanCompany);
        for (JobRequirement jr : dbJobs) {
            if (scoreTitle(jr.getJobTitle(), cleanRole, searchTerms) > 0) {
                List<String> skills = jr.getRequiredSkills().stream().map(Skill::getName).collect(Collectors.toList());
                if (skills.isEmpty()) {
                    skills = aiExtractionService.extractSkills(jr.getRawJobDescription());
                }
                return new CompanyRoleIntelResult(
                        jr.getCompany(),
                        jr.getJobTitle(),
                        "EMPLOYER_DATABASE",
                        "/api/jobs/" + jr.getId(),
                        String.format("Matched verified employer posting in SkillLoop DB for %s at %s.", jr.getJobTitle(), jr.getCompany()),
                        skills,
                        jr.getRawJobDescription()
                );
            }
        }

        // 5. Live DuckDuckGo HTML search fallback
        try {
            String expandedRoleQuery = searchTerms.stream().limit(2).collect(Collectors.joining(" "));
            String query = URLEncoder.encode(cleanCompany + " " + cleanRole + " " + expandedRoleQuery + " job skills requirements", StandardCharsets.UTF_8);
            String ddgUrl = "https://html.duckduckgo.com/html/?q=" + query;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ddgUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200 && resp.body() != null) {
                String plainWeb = stripHtml(resp.body());
                List<String> extracted = aiExtractionService.extractSkills(cleanRole + " " + plainWeb);
                if (extracted.size() >= 3) {
                    return new CompanyRoleIntelResult(
                            cleanCompany,
                            cleanRole,
                            "LIVE_WEB_SEARCH",
                            ddgUrl,
                            String.format("Fetched live web job requirements for '%s' at '%s' (%d skills identified).", cleanRole, cleanCompany, extracted.size()),
                            extracted,
                            String.format("Live web requirements for %s at %s. Required skills: %s.", cleanRole, cleanCompany, String.join(", ", extracted))
                    );
                }
            }
        } catch (Exception e) {
            log.debug("Live web search skipped for {} {}: {}", cleanCompany, cleanRole, e.getMessage());
        }

        // 6. Transparent role-taxonomy benchmark fallback (handles SDE/SWE/ML/AI/Frontend/Backend/Data/DevOps)
        List<String> roleSkills = resolveRoleBenchmarkSkills(cleanRole);
        return new CompanyRoleIntelResult(
                cleanCompany,
                cleanRole,
                "ROLE_BENCHMARK_FALLBACK",
                "",
                String.format("Live career board for '%s' was unreachable or had no public listing for '%s'; using SkillLoop's transparent industry benchmark.", cleanCompany, cleanRole),
                roleSkills,
                String.format("Industry benchmark for %s at %s. Required skills: %s.", cleanRole, cleanCompany, String.join(", ", roleSkills))
        );
    }

    private CompanyRoleIntelResult tryGreenhouse(String cleanCompany, String cleanRole, String slug, List<String> searchTerms) {
        if (slug.isEmpty()) return null;
        try {
            String ghUrl = "https://boards-api.greenhouse.io/v1/boards/" + slug + "/jobs?content=true";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ghUrl))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "SkillLoopAI/1.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null || !resp.body().contains("\"jobs\"")) return null;

            JsonNode jobs = objectMapper.readTree(resp.body()).path("jobs");
            if (!jobs.isArray() || jobs.isEmpty()) return null;

            JsonNode bestJob = null;
            int bestScore = 0;
            for (JsonNode j : jobs) {
                String title = j.path("title").asText("");
                int score = scoreTitle(title, cleanRole, searchTerms);
                if (score > bestScore) {
                    bestScore = score;
                    bestJob = j;
                }
            }
            if (bestJob == null) return null;

            String jobTitle = bestJob.path("title").asText(cleanRole);
            String plainContent = stripHtml(bestJob.path("content").asText(""));
            String jobUrl = bestJob.path("absolute_url").asText(ghUrl);
            List<String> extracted = aiExtractionService.extractSkills(jobTitle + " " + plainContent);
            if (extracted.isEmpty()) {
                extracted = resolveRoleBenchmarkSkills(jobTitle + " " + cleanRole);
            }
            String snippet = plainContent.length() > 800 ? plainContent.substring(0, 800) + "..." : plainContent;
            String jdText = String.format("%s — %s\nRequired Skills: %s\n\n%s",
                    jobTitle, cleanCompany, String.join(", ", extracted), snippet);
            return new CompanyRoleIntelResult(
                    cleanCompany,
                    jobTitle,
                    "LIVE_CAREER_BOARD (Greenhouse)",
                    jobUrl,
                    String.format("Fetched live '%s' posting directly from %s's Greenhouse career board (%d skills extracted).", jobTitle, cleanCompany, extracted.size()),
                    extracted,
                    jdText
            );
        } catch (Exception e) {
            log.debug("Greenhouse lookup skipped for {} ({}): {}", cleanCompany, slug, e.getMessage());
            return null;
        }
    }

    private CompanyRoleIntelResult tryAshby(String cleanCompany, String cleanRole, String slug, List<String> searchTerms) {
        if (slug.isEmpty()) return null;
        try {
            String url = "https://api.ashbyhq.com/posting-api/job-board/" + slug;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "SkillLoopAI/1.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null || !resp.body().contains("\"jobs\"")) return null;

            JsonNode jobs = objectMapper.readTree(resp.body()).path("jobs");
            if (!jobs.isArray() || jobs.isEmpty()) return null;

            JsonNode bestJob = null;
            int bestScore = 0;
            for (JsonNode j : jobs) {
                String title = j.path("title").asText("");
                int score = scoreTitle(title, cleanRole, searchTerms);
                if (score > bestScore) {
                    bestScore = score;
                    bestJob = j;
                }
            }
            if (bestJob == null) return null;

            String jobTitle = bestJob.path("title").asText(cleanRole);
            String plainContent = bestJob.path("descriptionPlain").asText("");
            if (plainContent.isBlank()) {
                plainContent = stripHtml(bestJob.path("descriptionHtml").asText(""));
            }
            String jobUrl = bestJob.path("jobUrl").asText(url);
            List<String> extracted = aiExtractionService.extractSkills(jobTitle + " " + plainContent);
            if (extracted.isEmpty()) {
                extracted = resolveRoleBenchmarkSkills(jobTitle + " " + cleanRole);
            }
            String snippet = plainContent.length() > 800 ? plainContent.substring(0, 800) + "..." : plainContent;
            String jdText = String.format("%s — %s\nRequired Skills: %s\n\n%s",
                    jobTitle, cleanCompany, String.join(", ", extracted), snippet);
            return new CompanyRoleIntelResult(
                    cleanCompany,
                    jobTitle,
                    "LIVE_CAREER_BOARD (Ashby)",
                    jobUrl,
                    String.format("Fetched live '%s' posting directly from %s's Ashby career board (%d skills extracted).", jobTitle, cleanCompany, extracted.size()),
                    extracted,
                    jdText
            );
        } catch (Exception e) {
            log.debug("Ashby lookup skipped for {} ({}): {}", cleanCompany, slug, e.getMessage());
            return null;
        }
    }

    private CompanyRoleIntelResult tryLever(String cleanCompany, String cleanRole, String slug, List<String> searchTerms) {
        if (slug.isEmpty()) return null;
        try {
            String url = "https://api.lever.co/v0/postings/" + slug + "?mode=json";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "SkillLoopAI/1.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null || !resp.body().trim().startsWith("[")) return null;

            JsonNode jobs = objectMapper.readTree(resp.body());
            if (!jobs.isArray() || jobs.isEmpty()) return null;

            JsonNode bestJob = null;
            int bestScore = 0;
            for (JsonNode j : jobs) {
                String title = j.path("text").asText("");
                int score = scoreTitle(title, cleanRole, searchTerms);
                if (score > bestScore) {
                    bestScore = score;
                    bestJob = j;
                }
            }
            if (bestJob == null) return null;

            String jobTitle = bestJob.path("text").asText(cleanRole);
            String plainContent = bestJob.path("descriptionPlain").asText("") + " " + bestJob.path("additionalPlain").asText("");
            String jobUrl = bestJob.path("hostedUrl").asText(url);
            List<String> extracted = aiExtractionService.extractSkills(jobTitle + " " + plainContent);
            if (extracted.isEmpty()) {
                extracted = resolveRoleBenchmarkSkills(jobTitle + " " + cleanRole);
            }
            String snippet = plainContent.trim().length() > 800 ? plainContent.trim().substring(0, 800) + "..." : plainContent.trim();
            String jdText = String.format("%s — %s\nRequired Skills: %s\n\n%s",
                    jobTitle, cleanCompany, String.join(", ", extracted), snippet);
            return new CompanyRoleIntelResult(
                    cleanCompany,
                    jobTitle,
                    "LIVE_CAREER_BOARD (Lever)",
                    jobUrl,
                    String.format("Fetched live '%s' posting directly from %s's Lever career board (%d skills extracted).", jobTitle, cleanCompany, extracted.size()),
                    extracted,
                    jdText
            );
        } catch (Exception e) {
            log.debug("Lever lookup skipped for {} ({}): {}", cleanCompany, slug, e.getMessage());
            return null;
        }
    }

    private List<String> buildCompanySlugs(String cleanCompany) {
        LinkedHashSet<String> slugs = new LinkedHashSet<>();
        String compact = cleanCompany.toLowerCase().replaceAll("[^a-z0-9]", "");
        String dashed = cleanCompany.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (!compact.isEmpty()) slugs.add(compact);
        if (!dashed.isEmpty()) slugs.add(dashed);
        return new ArrayList<>(slugs);
    }

    private List<String> expandRoleTerms(String cleanRole) {
        LinkedHashSet<String> terms = new LinkedHashSet<>();
        String lower = cleanRole.toLowerCase().trim();
        if (!lower.isEmpty()) {
            terms.add(lower);
        }
        String[] rawTokens = lower.split("[^a-z0-9]+");
        for (String tok : rawTokens) {
            if (tok.isBlank()) continue;
            if (ROLE_SYNONYMS.containsKey(tok)) {
                terms.addAll(ROLE_SYNONYMS.get(tok));
            } else if (tok.length() >= 2) {
                terms.add(tok);
            }
        }
        return new ArrayList<>(terms);
    }

    private int scoreTitle(String title, String cleanRole, List<String> expandedTerms) {
        String lowerTitle = title == null ? "" : title.toLowerCase();
        if (lowerTitle.isEmpty()) return 0;
        int score = 0;
        String lowerRole = cleanRole.toLowerCase().trim();
        if (!lowerRole.isEmpty() && lowerTitle.contains(lowerRole)) {
            score += 5;
        }
        for (String term : expandedTerms) {
            if (term.length() >= 2 && lowerTitle.contains(term)) {
                score += term.contains(" ") ? 3 : 1;
            }
        }
        return score;
    }

    private String stripHtml(String html) {
        if (html == null) return "";
        return html
                .replaceAll("<script[^>]*>[\\s\\S]*?</script>", " ")
                .replaceAll("<style[^>]*>[\\s\\S]*?</style>", " ")
                .replaceAll("&lt;", "<")
                .replaceAll("&gt;", ">")
                .replaceAll("&amp;", "&")
                .replaceAll("<[^>]+>", " ")
                .replaceAll("&[^;\\s]+;", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private List<String> resolveRoleBenchmarkSkills(String cleanRole) {
        List<String> extracted = aiExtractionService.extractSkills(cleanRole);
        if (extracted.size() >= 3) {
            return extracted;
        }
        String rLower = cleanRole.toLowerCase();
        if (rLower.contains("machine learning") || rLower.contains("ai") || rLower.matches(".*\\b(ml|mle|llm|nlp)\\b.*")) {
            return List.of("Python", "Machine Learning", "Deep Learning", "SQL", "Docker", "Kubernetes", "AWS", "Git");
        }
        if (rLower.contains("data") || rLower.contains("analyst") || rLower.matches(".*\\b(ds|da)\\b.*")) {
            return List.of("SQL", "Python", "Excel", "Power BI", "Statistics", "ETL Pipelines", "Communication");
        }
        if (rLower.contains("frontend") || rLower.contains("front-end") || rLower.contains("react") || rLower.matches(".*\\bfe\\b.*")) {
            return List.of("TypeScript", "JavaScript", "React", "Tailwind CSS", "REST API", "Git");
        }
        if (rLower.contains("java") || rLower.contains("spring") || rLower.contains("backend") || rLower.matches(".*\\bbe\\b.*")) {
            return List.of("Java", "Spring Boot", "SQL", "PostgreSQL", "REST API", "Docker", "Git", "CI/CD");
        }
        if (rLower.contains("cloud") || rLower.contains("devops") || rLower.matches(".*\\bsre\\b.*")) {
            return List.of("AWS", "Docker", "Kubernetes", "Linux", "CI/CD", "Python", "Git");
        }
        if (rLower.contains("full stack") || rLower.contains("fullstack")) {
            return List.of("TypeScript", "JavaScript", "React", "Node.js", "SQL", "PostgreSQL", "REST API", "Docker", "Git");
        }
        if (rLower.contains("software") || rLower.contains("developer") || rLower.contains("engineer") || rLower.matches(".*\\b(sde|swe|sde1|sde2)\\b.*")) {
            return List.of("Python", "Java", "C++", "SQL", "REST API", "Docker", "Git", "Linux", "CI/CD");
        }
        return List.of("Python", "SQL", "Git", "Communication", "Problem Solving");
    }
}