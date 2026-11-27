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
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CompanyRoleIntelService {

    private static final Logger log = LoggerFactory.getLogger(CompanyRoleIntelService.class);

    private final AiSkillExtractionService aiExtractionService;
    private final JobRequirementRepository jobRequirementRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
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
        String slug = cleanCompany.toLowerCase().replaceAll("[^a-z0-9]", "");

        // 1. Try live Greenhouse public jobs API for the company
        try {
            String ghUrl = "https://boards-api.greenhouse.io/v1/boards/" + slug + "/jobs?content=true";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ghUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "SkillLoopAI/1.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200 && resp.body() != null && resp.body().contains("\"jobs\"")) {
                JsonNode root = objectMapper.readTree(resp.body());
                JsonNode jobs = root.path("jobs");
                if (jobs.isArray() && !jobs.isEmpty()) {
                    String roleLower = cleanRole.toLowerCase();
                    List<String> roleTokens = Arrays.stream(roleLower.split("\\s+"))
                            .filter(t -> t.length() > 2)
                            .toList();

                    JsonNode bestJob = null;
                    int bestScore = -1;
                    for (JsonNode j : jobs) {
                        String title = j.path("title").asText("").toLowerCase();
                        int score = 0;
                        for (String tok : roleTokens) {
                            if (title.contains(tok)) score++;
                        }
                        if (score > bestScore) {
                            bestScore = score;
                            bestJob = j;
                        }
                    }

                    if (bestJob != null && bestScore > 0) {
                        String jobTitle = bestJob.path("title").asText(cleanRole);
                        String contentHtml = bestJob.path("content").asText("");
                        String plainContent = contentHtml.replaceAll("<[^>]+>", " ").replaceAll("&[^;]+;", " ").replaceAll("\\s+", " ").trim();
                        String jobUrl = bestJob.path("absolute_url").asText(ghUrl);
                        List<String> extracted = aiExtractionService.extractSkills(jobTitle + " " + plainContent);
                        if (!extracted.isEmpty()) {
                            String snippet = plainContent.length() > 700 ? plainContent.substring(0, 700) + "..." : plainContent;
                            return new CompanyRoleIntelResult(
                                    cleanCompany,
                                    jobTitle,
                                    "LIVE_CAREER_BOARD (Greenhouse)",
                                    jobUrl,
                                    String.format("Fetched live '%s' posting directly from %s's Greenhouse career board (%d skills extracted).", jobTitle, cleanCompany, extracted.size()),
                                    extracted,
                                    snippet
                            );
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Greenhouse lookup skipped for {}: {}", cleanCompany, e.getMessage());
        }

        // 2. Try live DuckDuckGo HTML search for "<company> <role> skills requirements"
        try {
            String query = URLEncoder.encode(cleanCompany + " " + cleanRole + " job requirements skills", StandardCharsets.UTF_8);
            String ddgUrl = "https://html.duckduckgo.com/html/?q=" + query;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ddgUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200 && resp.body() != null) {
                String plainWeb = resp.body()
                        .replaceAll("<script[^>]*>[\\s\\S]*?</script>", " ")
                        .replaceAll("<style[^>]*>[\\s\\S]*?</style>", " ")
                        .replaceAll("<[^>]+>", " ")
                        .replaceAll("\\s+", " ")
                        .trim();
                List<String> extracted = aiExtractionService.extractSkills(cleanRole + " " + plainWeb);
                if (extracted.size() >= 2) {
                    return new CompanyRoleIntelResult(
                            cleanCompany,
                            cleanRole,
                            "LIVE_WEB_SEARCH",
                            ddgUrl,
                            String.format("Fetched live web job requirements for '%s' at '%s' (%d skills identified).", cleanRole, cleanCompany, extracted.size()),
                            extracted,
                            String.format("Live web requirements for %s at %s: %s.", cleanRole, cleanCompany, String.join(", ", extracted))
                    );
                }
            }
        } catch (Exception e) {
            log.debug("Live web search skipped for {} {}: {}", cleanCompany, cleanRole, e.getMessage());
        }

        // 3. Check local Employer JobRequirement database
        List<JobRequirement> dbJobs = jobRequirementRepository.findByCompanyIgnoreCase(cleanCompany);
        for (JobRequirement jr : dbJobs) {
            if (jr.getJobTitle().toLowerCase().contains(cleanRole.toLowerCase())
                    || cleanRole.toLowerCase().contains(jr.getJobTitle().toLowerCase())) {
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

        // 4. Transparent role-taxonomy fallback (clearly labeled as NOT live web data)
        List<String> roleSkills = aiExtractionService.extractSkills(cleanRole);
        if (roleSkills.isEmpty()) {
            String rLower = cleanRole.toLowerCase();
            if (rLower.contains("data") || rLower.contains("analyst")) {
                roleSkills = List.of("SQL", "Python", "Excel", "Power BI", "Statistics", "Communication");
            } else if (rLower.contains("java") || rLower.contains("backend")) {
                roleSkills = List.of("Java", "Spring Boot", "SQL", "REST API", "Docker", "Git");
            } else if (rLower.contains("full stack") || rLower.contains("software") || rLower.contains("developer")) {
                roleSkills = List.of("JavaScript", "TypeScript", "React", "Node.js", "SQL", "Git", "Docker");
            } else if (rLower.contains("cloud") || rLower.contains("devops")) {
                roleSkills = List.of("AWS", "Docker", "Kubernetes", "Linux", "CI/CD", "Python");
            } else {
                roleSkills = List.of("Python", "SQL", "Git", "Communication", "Problem Solving");
            }
        }

        return new CompanyRoleIntelResult(
                cleanCompany,
                cleanRole,
                "ROLE_BENCHMARK_FALLBACK",
                "",
                String.format("Live career page for '%s' was unreachable or blocked automated access; using SkillLoop's transparent industry benchmark for '%s'.", cleanCompany, cleanRole),
                roleSkills,
                String.format("Role benchmark for %s (%s): %s.", cleanRole, cleanCompany, String.join(", ", roleSkills))
        );
    }
}
