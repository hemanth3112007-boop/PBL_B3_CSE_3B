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
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class CompanyRoleIntelService {

    private static final Logger log = LoggerFactory.getLogger(CompanyRoleIntelService.class);
    private static final long CACHE_TTL_SECONDS = 900;
    private static final int MAX_CACHE_ENTRIES = 200;
    private static final int MIN_TITLE_MATCH_SCORE = 3;

    private static final Set<String> GENERIC_TERMS = Set.of(
            "engineer", "senior", "junior", "staff", "lead", "principal", "manager",
            "associate", "intern", "specialist", "consultant", "analyst", "data", "product"
    );

    private static final Set<String> OFF_TOPIC_FOR_TECH = Set.of(
            "mental health", "support worker", "care worker", "nurse", "nursing", "clinician",
            "housekeeping", "cleaner", "driver", "warehouse", "barista", "chef", "cashier",
            "receptionist", "dentist", "pharmacist", "therapist", "custodian", "janitor"
    );

    // Major companies hosting on proprietary career portals or whose short acronyms collide with unrelated ATS boards
    private static final Set<String> NON_PUBLIC_ATS_COMPANIES = Set.of(
            "tcs", "tataconsultancyservices", "infosys", "wipro", "hcl", "hcltech",
            "cognizant", "accenture", "capgemini", "techmahindra", "ltimindtree",
            "ibm", "sap", "hp", "hpe", "ge", "gm", "ey", "pwc", "kpmg", "deloitte",
            "google", "microsoft", "amazon", "aws", "meta", "facebook", "apple",
            "netflix", "nvidia", "oracle", "salesforce", "cisco", "intel", "qualcomm",
            "uber", "flipkart", "swiggy", "zomato", "jpmorgan", "goldmansachs", "morganstanley"
    );

    // Verified public ATS board slugs where company display name differs from board slug
    private static final Map<String, List<String>> VERIFIED_ATS_SLUGS = Map.ofEntries(
            Map.entry("googledeepmind", List.of("deepmind")),
            Map.entry("deepmind", List.of("deepmind")),
            Map.entry("openai", List.of("openai")),
            Map.entry("anthropic", List.of("anthropic")),
            Map.entry("stripe", List.of("stripe")),
            Map.entry("databricks", List.of("databricks")),
            Map.entry("cloudflare", List.of("cloudflare")),
            Map.entry("coinbase", List.of("coinbase")),
            Map.entry("airbnb", List.of("airbnb")),
            Map.entry("figma", List.of("figma")),
            Map.entry("discord", List.of("discord")),
            Map.entry("scaleai", List.of("scaleai")),
            Map.entry("xai", List.of("xai")),
            Map.entry("perplexity", List.of("perplexity")),
            Map.entry("perplexityai", List.of("perplexity")),
            Map.entry("notion", List.of("notion")),
            Map.entry("vercel", List.of("vercel")),
            Map.entry("linear", List.of("linear")),
            Map.entry("ramp", List.of("ramp")),
            Map.entry("cohere", List.of("cohere")),
            Map.entry("cursor", List.of("anysphere")),
            Map.entry("anysphere", List.of("anysphere")),
            Map.entry("razorpay", List.of("razorpaysoftwareprivatelimited", "razorpay"))
    );

    private static final Map<String, List<String>> COMPANY_DB_ALIASES = Map.of(
            "tcs", List.of("tcs", "tata consultancy services"),
            "tataconsultancyservices", List.of("tcs", "tata consultancy services"),
            "googledeepmind", List.of("google deepmind", "deepmind", "google"),
            "aws", List.of("aws", "amazon", "amazon web services")
    );

    private static final Map<String, List<String>> ROLE_SYNONYMS = Map.ofEntries(
            Map.entry("sde", List.of("software engineer", "software developer", "sde", "software", "developer", "backend", "fullstack", "systems")),
            Map.entry("swe", List.of("software engineer", "software developer", "research engineer", "swe", "software", "developer", "backend", "fullstack", "systems")),
            Map.entry("sde1", List.of("software engineer", "software developer", "software", "developer", "backend")),
            Map.entry("sde2", List.of("senior software engineer", "software engineer", "software", "developer", "backend")),
            Map.entry("ml", List.of("machine learning", "ml engineer", "research scientist", "deep learning", "nlp", "ai engineer")),
            Map.entry("mle", List.of("machine learning engineer", "machine learning", "research engineer", "ai engineer", "inference")),
            Map.entry("ai", List.of("ai engineer", "machine learning", "research engineer", "research scientist", "llm", "genai")),
            Map.entry("ds", List.of("data scientist", "data science", "machine learning", "analytics")),
            Map.entry("da", List.of("data analyst", "business intelligence", "analytics")),
            Map.entry("fe", List.of("frontend engineer", "front-end engineer", "frontend", "front-end", "react", "web developer")),
            Map.entry("be", List.of("backend engineer", "back-end engineer", "backend", "back-end", "distributed systems", "api engineer")),
            Map.entry("sre", List.of("site reliability", "reliability engineer", "devops", "infrastructure", "platform engineer", "cloud engineer")),
            Map.entry("devops", List.of("devops", "site reliability", "infrastructure", "cloud engineer", "platform engineer")),
            Map.entry("pm", List.of("product manager", "technical product manager"))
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

        // 1. Live Greenhouse public boards API
        for (String slug : slugs) {
            CompanyRoleIntelResult gh = tryGreenhouse(cleanCompany, cleanRole, slug, searchTerms);
            if (gh != null) return gh;
        }

        // 2. Live Ashby public job board API
        for (String slug : slugs) {
            CompanyRoleIntelResult ashby = tryAshby(cleanCompany, cleanRole, slug, searchTerms);
            if (ashby != null) return ashby;
        }

        // 3. Live Lever public postings API
        for (String slug : slugs) {
            CompanyRoleIntelResult lever = tryLever(cleanCompany, cleanRole, slug, searchTerms);
            if (lever != null) return lever;
        }

        // 4. Local Employer JobRequirement database (supports company aliases)
        CompanyRoleIntelResult dbMatch = tryEmployerDatabase(cleanCompany, cleanRole, searchTerms);
        if (dbMatch != null) return dbMatch;

        // 5. Live DuckDuckGo HTML search fallback (extracts from result snippets only)
        CompanyRoleIntelResult webMatch = tryWebSearch(cleanCompany, cleanRole, searchTerms);
        if (webMatch != null) return webMatch;

        // 6. Transparent role-taxonomy benchmark fallback
        List<String> roleSkills = resolveRoleBenchmarkSkills(cleanRole);
        return new CompanyRoleIntelResult(
                cleanCompany,
                cleanRole,
                "ROLE_BENCHMARK_FALLBACK",
                "",
                String.format("No verified public ATS listing found for '%s' at '%s'; using SkillLoop's industry role benchmark (%d skills).",
                        cleanRole, cleanCompany, roleSkills.size()),
                roleSkills,
                String.format("Industry benchmark for %s at %s. Required skills: %s.", cleanRole, cleanCompany, String.join(", ", roleSkills))
        );
    }

    private CompanyRoleIntelResult tryEmployerDatabase(String cleanCompany, String cleanRole, List<String> searchTerms) {
        String compact = cleanCompany.toLowerCase().replaceAll("[^a-z0-9]", "");
        Set<String> candidateNames = new LinkedHashSet<>();
        candidateNames.add(cleanCompany.toLowerCase());
        candidateNames.addAll(COMPANY_DB_ALIASES.getOrDefault(compact, List.of()));

        List<JobRequirement> dbJobs = new ArrayList<>();
        for (String name : candidateNames) {
            dbJobs.addAll(jobRequirementRepository.findByCompanyIgnoreCase(name));
        }

        JobRequirement best = null;
        int bestScore = 0;
        for (JobRequirement jr : dbJobs) {
            int score = scoreTitle(jr.getJobTitle(), cleanRole, searchTerms);
            if (score >= MIN_TITLE_MATCH_SCORE && score > bestScore) {
                bestScore = score;
                best = jr;
            }
        }
        if (best == null) return null;

        List<String> skills = best.getRequiredSkills().stream().map(Skill::getName).collect(Collectors.toList());
        if (skills.isEmpty()) {
            skills = aiExtractionService.extractSkills(best.getRawJobDescription());
        }
        return new CompanyRoleIntelResult(
                best.getCompany(),
                best.getJobTitle(),
                "EMPLOYER_DATABASE",
                "/api/jobs/" + best.getId(),
                String.format("Matched verified employer posting in SkillLoop DB for %s at %s.", best.getJobTitle(), best.getCompany()),
                skills,
                best.getRawJobDescription()
        );
    }

    private CompanyRoleIntelResult tryWebSearch(String cleanCompany, String cleanRole, List<String> searchTerms) {
        try {
            String expandedRoleQuery = searchTerms.stream().limit(2).collect(Collectors.joining(" "));
            String query = URLEncoder.encode(cleanCompany + " " + expandedRoleQuery + " job description required skills", StandardCharsets.UTF_8);
            String ddgUrl = "https://html.duckduckgo.com/html/?q=" + query;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ddgUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null) return null;
            String body = resp.body();
            if (!body.contains("result__snippet")) return null;

            String plainWeb = stripHtml(body);
            List<String> extracted = aiExtractionService.extractSkills(plainWeb);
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
        } catch (Exception e) {
            log.debug("Live web search skipped for {} {}: {}", cleanCompany, cleanRole, e.getMessage());
        }
        return null;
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

            JsonNode bestJob = pickBestJob(jobs, "title", cleanRole, searchTerms);
            if (bestJob == null) return null;

            String jobTitle = bestJob.path("title").asText(cleanRole);
            String plainContent = stripHtml(bestJob.path("content").asText(""));
            String jobUrl = bestJob.path("absolute_url").asText(ghUrl);
            return buildAtsResult(cleanCompany, cleanRole, jobTitle, plainContent, jobUrl, "LIVE_CAREER_BOARD (Greenhouse)");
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

            JsonNode bestJob = pickBestJob(jobs, "title", cleanRole, searchTerms);
            if (bestJob == null) return null;

            String jobTitle = bestJob.path("title").asText(cleanRole);
            String plainContent = bestJob.path("descriptionPlain").asText("");
            if (plainContent.isBlank()) {
                plainContent = stripHtml(bestJob.path("descriptionHtml").asText(""));
            }
            String jobUrl = bestJob.path("jobUrl").asText(url);
            return buildAtsResult(cleanCompany, cleanRole, jobTitle, plainContent, jobUrl, "LIVE_CAREER_BOARD (Ashby)");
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

            JsonNode bestJob = pickBestJob(jobs, "text", cleanRole, searchTerms);
            if (bestJob == null) return null;

            String jobTitle = bestJob.path("text").asText(cleanRole);
            String plainContent = (bestJob.path("descriptionPlain").asText("") + " " + bestJob.path("additionalPlain").asText("")).trim();
            String jobUrl = bestJob.path("hostedUrl").asText(url);
            return buildAtsResult(cleanCompany, cleanRole, jobTitle, plainContent, jobUrl, "LIVE_CAREER_BOARD (Lever)");
        } catch (Exception e) {
            log.debug("Lever lookup skipped for {} ({}): {}", cleanCompany, slug, e.getMessage());
            return null;
        }
    }

    private JsonNode pickBestJob(JsonNode jobs, String titleField, String cleanRole, List<String> searchTerms) {
        JsonNode bestJob = null;
        int bestScore = 0;
        for (JsonNode j : jobs) {
            String title = j.path(titleField).asText("");
            int score = scoreTitle(title, cleanRole, searchTerms);
            if (score >= MIN_TITLE_MATCH_SCORE && score > bestScore) {
                bestScore = score;
                bestJob = j;
            }
        }
        return bestJob;
    }

    private CompanyRoleIntelResult buildAtsResult(
            String cleanCompany, String cleanRole, String jobTitle, String plainContent, String jobUrl, String sourceLabel) {
        List<String> extracted = aiExtractionService.extractSkills(jobTitle + " " + plainContent);
        if (extracted.size() < 2 && isTechnicalRole(cleanRole)) {
            log.debug("Rejected low-signal ATS posting '{}' ({} skills) for tech role '{}'", jobTitle, extracted.size(), cleanRole);
            return null;
        }
        if (extracted.isEmpty()) {
            extracted = resolveRoleBenchmarkSkills(jobTitle + " " + cleanRole);
        }
        String snippet = plainContent.length() > 800 ? plainContent.substring(0, 800) + "..." : plainContent;
        String jdText = String.format("%s - %s\nRequired Skills: %s\n\n%s",
                jobTitle, cleanCompany, String.join(", ", extracted), snippet);
        return new CompanyRoleIntelResult(
                cleanCompany,
                jobTitle,
                sourceLabel,
                jobUrl,
                String.format("Fetched live '%s' posting from %s (%d skills extracted).", jobTitle, cleanCompany, extracted.size()),
                extracted,
                jdText
        );
    }

    List<String> buildCompanySlugs(String cleanCompany) {
        if (cleanCompany == null || cleanCompany.isBlank()) return List.of();
        String compact = cleanCompany.toLowerCase().replaceAll("[^a-z0-9]", "");
        if (VERIFIED_ATS_SLUGS.containsKey(compact)) {
            return VERIFIED_ATS_SLUGS.get(compact);
        }
        if (NON_PUBLIC_ATS_COMPANIES.contains(compact)) {
            return List.of();
        }
        String stripped = cleanCompany.toLowerCase()
                .replaceAll("\\b(inc|ltd|llc|corp|corporation|pvt|private|limited|technologies|technology|services|labs)\\b", " ")
                .trim();
        String strippedCompact = stripped.replaceAll("[^a-z0-9]", "");
        String strippedDashed = stripped.replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (NON_PUBLIC_ATS_COMPANIES.contains(strippedCompact)) {
            return List.of();
        }
        // Prevent 2-3 letter acronyms from colliding with unrelated Greenhouse/Lever/Ashby boards
        if (compact.length() < 4 && strippedCompact.length() < 4) {
            return List.of();
        }

        LinkedHashSet<String> slugs = new LinkedHashSet<>();
        if (strippedCompact.length() >= 4) slugs.add(strippedCompact);
        if (strippedDashed.length() >= 4) slugs.add(strippedDashed);
        if (compact.length() >= 4) slugs.add(compact);
        return new ArrayList<>(slugs);
    }

    List<String> expandRoleTerms(String cleanRole) {
        LinkedHashSet<String> terms = new LinkedHashSet<>();
        String lower = cleanRole == null ? "" : cleanRole.toLowerCase().trim();
        if (!lower.isEmpty()) {
            terms.add(lower);
        }
        for (String tok : lower.split("[^a-z0-9]+")) {
            if (tok.isBlank()) continue;
            if (ROLE_SYNONYMS.containsKey(tok)) {
                terms.addAll(ROLE_SYNONYMS.get(tok));
            } else if (tok.length() >= 2) {
                terms.add(tok);
            }
        }
        return new ArrayList<>(terms);
    }

    int scoreTitle(String title, String cleanRole, List<String> expandedTerms) {
        String lowerTitle = title == null ? "" : title.toLowerCase().trim();
        if (lowerTitle.isEmpty()) return 0;

        if (isTechnicalRole(cleanRole)) {
            for (String blocked : OFF_TOPIC_FOR_TECH) {
                if (containsWholeTerm(lowerTitle, blocked)) {
                    return 0;
                }
            }
        }

        int score = 0;
        String lowerRole = cleanRole == null ? "" : cleanRole.toLowerCase().trim();
        if (!lowerRole.isEmpty() && containsWholeTerm(lowerTitle, lowerRole)) {
            score += 6;
        }
        for (String term : expandedTerms) {
            if (term.length() < 2 || term.equals(lowerRole)) continue;
            if (containsWholeTerm(lowerTitle, term)) {
                if (term.contains(" ")) {
                    score += 5;
                } else if (GENERIC_TERMS.contains(term)) {
                    score += 1;
                } else {
                    score += 3;
                }
            }
        }
        return score;
    }

    private boolean containsWholeTerm(String haystack, String term) {
        Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term) + "(?![a-z0-9])");
        return p.matcher(haystack).find();
    }

    private boolean isTechnicalRole(String cleanRole) {
        if (cleanRole == null) return false;
        String lower = cleanRole.toLowerCase();
        return lower.matches(".*\\b(swe|sde|sde1|sde2|ml|mle|ai|ds|da|fe|be|sre|devops|software|developer|engineer|backend|frontend|fullstack|data|cloud|security|qa)\\b.*");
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