package com.skillloop.skills;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetAddress;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class LiveJobListingService {

    private static final Logger log = LoggerFactory.getLogger(LiveJobListingService.class);
    private static final long CACHE_TTL_SECONDS = 600;
    private static final int MAX_CACHE_ENTRIES = 100;
    private static final int MAX_RESULTS = 8;
    private static final int MAX_DESC_CHARS = 10000;
    private static final String USER_AGENT = "SkillLoopAI-CareerFetcher/1.0";

    private static final Set<String> LEGAL_SUFFIXES = Set.of(
            "inc", "incorporated", "ltd", "limited", "llc", "llp", "corp", "corporation",
            "pvt", "private", "pbc", "plc", "co", "company", "group", "holdings", "gmbh"
    );

    private static final Set<String> GENERIC_ROLE_WORDS = Set.of(
            "engineer", "developer", "senior", "junior", "staff", "lead", "principal",
            "manager", "associate", "intern", "specialist", "consultant", "analyst",
            "architect", "director", "head", "member", "technical", "trainee"
    );

    private static final Map<String, List<String>> ROLE_EXPANSIONS = Map.ofEntries(
            Map.entry("swe", List.of("software engineer", "software developer", "software")),
            Map.entry("sde", List.of("software engineer", "software developer", "software development engineer", "software")),
            Map.entry("sde1", List.of("software engineer", "junior software engineer", "software developer")),
            Map.entry("sde2", List.of("software engineer", "senior software engineer")),
            Map.entry("be", List.of("backend engineer", "back-end engineer", "backend")),
            Map.entry("fe", List.of("frontend engineer", "front-end engineer", "frontend")),
            Map.entry("fs", List.of("full stack", "fullstack", "full-stack")),
            Map.entry("ml", List.of("machine learning", "ml engineer", "research engineer")),
            Map.entry("mle", List.of("machine learning engineer", "machine learning")),
            Map.entry("ai", List.of("ai engineer", "machine learning", "research engineer", "inference")),
            Map.entry("ds", List.of("data scientist", "data science")),
            Map.entry("de", List.of("data engineer", "analytics engineer")),
            Map.entry("da", List.of("data analyst", "business intelligence")),
            Map.entry("sre", List.of("site reliability", "devops", "infrastructure engineer", "platform engineer")),
            Map.entry("qa", List.of("quality assurance", "test engineer", "sdet")),
            Map.entry("sdet", List.of("sdet", "test automation", "quality assurance")),
            Map.entry("pm", List.of("product manager")),
            Map.entry("tpm", List.of("technical program manager", "technical product manager")),
            Map.entry("ux", List.of("product designer", "ux designer", "user experience"))
    );

    public record LiveJobListing(
            String id,
            String company,
            String title,
            String location,
            String department,
            String source,
            String url,
            String descriptionText,
            List<String> extractedSkills
    ) {}

    public record LiveJobSearchResponse(
            boolean found,
            String company,
            String roleQuery,
            String source,
            String message,
            int totalOpeningsScanned,
            List<LiveJobListing> listings
    ) {}

    private record BoardSnapshot(String companyName, String source, List<LiveJobListing> allJobs, Instant fetchedAt) {}
    private record ScoredListing(LiveJobListing listing, int score) {}
    record WorkdayBoard(String displayName, String tenant, String wdHost, String site) {}

    private static final Map<String, WorkdayBoard> WORKDAY_BOARDS = Map.ofEntries(
            Map.entry("rollsroyce", new WorkdayBoard("Rolls-Royce", "rollsroyce", "wd3", "professional")),
            Map.entry("rollroyce", new WorkdayBoard("Rolls-Royce", "rollsroyce", "wd3", "professional")),
            Map.entry("rollsroyceplc", new WorkdayBoard("Rolls-Royce", "rollsroyce", "wd3", "professional")),
            Map.entry("nvidia", new WorkdayBoard("NVIDIA", "nvidia", "wd5", "NVIDIAExternalCareerSite")),
            Map.entry("boeing", new WorkdayBoard("Boeing", "boeing", "wd1", "EXTERNAL_CAREERS")),
            Map.entry("airbus", new WorkdayBoard("Airbus", "ag", "wd3", "Airbus")),
            Map.entry("intel", new WorkdayBoard("Intel", "intel", "wd1", "External")),
            Map.entry("adobe", new WorkdayBoard("Adobe", "adobe", "wd5", "external_experienced")),
            Map.entry("salesforce", new WorkdayBoard("Salesforce", "salesforce", "wd1", "External_Career_Site"))
    );

    private final AiSkillExtractionService aiExtractionService;
    private final JobRequirementRepository jobRequirementRepository;
    private final ObjectMapper objectMapper;
    private final SkillIntelligenceProvider skillIntelligenceProvider;
    private final HttpClient atsHttpClient;
    private final HttpClient safeUrlClient;
    private final Map<String, BoardSnapshot> boardCache = new ConcurrentHashMap<>();

    public LiveJobListingService(
            AiSkillExtractionService aiExtractionService,
            JobRequirementRepository jobRequirementRepository,
            ObjectMapper objectMapper) {
        this(aiExtractionService, jobRequirementRepository, objectMapper, null);
    }

    @Autowired
    public LiveJobListingService(
            AiSkillExtractionService aiExtractionService,
            JobRequirementRepository jobRequirementRepository,
            ObjectMapper objectMapper,
            SkillIntelligenceProvider skillIntelligenceProvider) {
        this.aiExtractionService = aiExtractionService;
        this.jobRequirementRepository = jobRequirementRepository;
        this.objectMapper = objectMapper;
        this.skillIntelligenceProvider = skillIntelligenceProvider;
        this.atsHttpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.safeUrlClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Transactional(readOnly = true)
    public LiveJobSearchResponse searchLiveJobs(String company, String role, String jobUrl) {
        String cleanUrl = jobUrl != null ? jobUrl.trim() : "";
        if (!cleanUrl.isEmpty()) {
            return fetchFromDirectUrl(cleanUrl, company, role);
        }

        String cleanCompany = company != null ? company.trim() : "";
        String cleanRole = role != null ? role.trim() : "";
        if (cleanCompany.isEmpty()) {
            throw new IllegalArgumentException("Enter a company name (e.g. Anthropic, OpenAI, Stripe) or paste a direct job URL.");
        }

        // 1. Check verified internal SkillLoop Employer DB first
        List<LiveJobListing> dbMatches = searchEmployerDatabase(cleanCompany, cleanRole);
        if (!dbMatches.isEmpty()) {
            return new LiveJobSearchResponse(
                    true,
                    dbMatches.get(0).company(),
                    cleanRole,
                    "EMPLOYER_DATABASE",
                    String.format("Found %d verified employer posting(s) in SkillLoop DB for %s.", dbMatches.size(), dbMatches.get(0).company()),
                    dbMatches.size(),
                    dbMatches
            );
        }

        // 2. Check verified Workday public CXS boards (supports server-side searchText)
        String cacheKey = normalizeCompact(cleanCompany);
        WorkdayBoard wdBoard = resolveWorkdayBoard(cleanCompany);
        if (wdBoard != null) {
            LiveJobSearchResponse wdResp = searchWorkdayBoard(wdBoard, cleanRole);
            if (wdResp != null) {
                return wdResp;
            }
        }

        // 3. Check cached live board snapshot (Greenhouse / Ashby / Lever / Workable)
        BoardSnapshot snapshot = boardCache.get(cacheKey);
        if (snapshot == null || Instant.now().minusSeconds(CACHE_TTL_SECONDS).isAfter(snapshot.fetchedAt())) {
            snapshot = fetchVerifiedPublicBoard(cleanCompany);
            if (snapshot != null) {
                if (boardCache.size() >= MAX_CACHE_ENTRIES) {
                    boardCache.clear();
                }
                boardCache.put(cacheKey, snapshot);
            }
        }

        if (snapshot == null || snapshot.allJobs().isEmpty()) {
            return new LiveJobSearchResponse(
                    false,
                    cleanCompany,
                    cleanRole,
                    "NOT_FOUND",
                    String.format("No public Greenhouse, Ashby, Lever, Workable, or indexed Workday board was found for '%s'. Paste the direct job posting URL (including any myworkdayjobs.com link) or upload/paste the JD below.", cleanCompany),
                    0,
                    List.of()
            );
        }

        List<LiveJobListing> ranked = rankJobsWithAiOrHeuristic(snapshot.companyName(), snapshot.allJobs(), cleanRole);
        if (ranked.isEmpty()) {
            List<LiveJobListing> fallback = snapshot.allJobs().stream().limit(5).toList();
            return new LiveJobSearchResponse(
                    true,
                    snapshot.companyName(),
                    cleanRole,
                    snapshot.source(),
                    String.format("Scanned %d live openings at %s (%s), but none matched '%s' directly. Showing %d current openings so you can pick one.",
                            snapshot.allJobs().size(), snapshot.companyName(), snapshot.source(), cleanRole, fallback.size()),
                    snapshot.allJobs().size(),
                    fallback
            );
        }

        return new LiveJobSearchResponse(
                true,
                snapshot.companyName(),
                cleanRole,
                snapshot.source(),
                String.format("Found %d matching live opening(s) out of %d at %s via %s. Select a listing below to load its full JD.",
                        ranked.size(), snapshot.allJobs().size(), snapshot.companyName(), snapshot.source()),
                snapshot.allJobs().size(),
                ranked
        );
    }

    private BoardSnapshot fetchVerifiedPublicBoard(String cleanCompany) {
        List<String> slugs = buildSlugCandidates(cleanCompany);
        for (String slug : slugs) {
            BoardSnapshot gh = tryGreenhouse(slug, cleanCompany);
            if (gh != null) return gh;

            BoardSnapshot ashby = tryAshby(slug, cleanCompany);
            if (ashby != null) return ashby;

            BoardSnapshot lever = tryLever(slug, cleanCompany);
            if (lever != null) return lever;

            BoardSnapshot workable = tryWorkable(slug, cleanCompany);
            if (workable != null) return workable;
        }
        return null;
    }

    private BoardSnapshot tryGreenhouse(String slug, String queryCompany) {
        try {
            String encoded = URLEncoder.encode(slug, StandardCharsets.UTF_8);
            // Step A: Verify real board organization name first to prevent slug collisions
            HttpResponse<String> metaResp = getAtsJson("https://boards-api.greenhouse.io/v1/boards/" + encoded);
            if (metaResp == null || metaResp.statusCode() != 200) return null;

            JsonNode meta = objectMapper.readTree(metaResp.body());
            String boardName = meta.path("name").asText("").trim();
            if (boardName.isEmpty() || !matchesCompanyNameStrictly(queryCompany, boardName)) {
                log.debug("Greenhouse board '{}' resolved to '{}', rejecting mismatch for '{}'", slug, boardName, queryCompany);
                return null;
            }

            // Step B: Fetch all open jobs with full descriptions
            HttpResponse<String> jobsResp = getAtsJson("https://boards-api.greenhouse.io/v1/boards/" + encoded + "/jobs?content=true");
            if (jobsResp == null || jobsResp.statusCode() != 200) return null;

            JsonNode root = objectMapper.readTree(jobsResp.body());
            JsonNode jobsNode = root.path("jobs");
            if (!jobsNode.isArray() || jobsNode.isEmpty()) return null;

            List<LiveJobListing> listings = new ArrayList<>();
            for (JsonNode j : jobsNode) {
                String title = j.path("title").asText("").trim();
                if (title.isEmpty()) continue;
                String id = j.path("id").asText("");
                String location = j.path("location").path("name").asText("").trim();
                String dept = (j.path("departments").isArray() && !j.path("departments").isEmpty())
                        ? j.path("departments").get(0).path("name").asText("").trim() : "";
                String url = j.path("absolute_url").asText("").trim();
                String desc = cleanHtmlToPlainText(j.path("content").asText(""));
                if (desc.isEmpty()) desc = title + " at " + boardName;
                listings.add(new LiveJobListing(
                        "gh-" + id, boardName, title, location, dept, "GREENHOUSE", url,
                        truncate(desc, MAX_DESC_CHARS),
                        aiExtractionService.extractSkills(title + "\n" + desc)
                ));
            }
            return listings.isEmpty() ? null : new BoardSnapshot(boardName, "GREENHOUSE", listings, Instant.now());
        } catch (Exception e) {
            log.debug("Greenhouse lookup failed for slug '{}': {}", slug, e.getMessage());
            return null;
        }
    }

    private BoardSnapshot tryAshby(String slug, String queryCompany) {
        try {
            String encoded = URLEncoder.encode(slug, StandardCharsets.UTF_8);
            HttpResponse<String> resp = getAtsJson("https://api.ashbyhq.com/posting-api/job-board/" + encoded);
            if (resp == null || resp.statusCode() != 200) return null;

            JsonNode root = objectMapper.readTree(resp.body());
            JsonNode jobsNode = root.path("jobs");
            if (!jobsNode.isArray() || jobsNode.isEmpty()) return null;

            List<LiveJobListing> listings = new ArrayList<>();
            int companyMentionHits = 0;
            int sampled = 0;
            for (JsonNode j : jobsNode) {
                if (j.has("isListed") && !j.path("isListed").asBoolean(true)) continue;
                String title = j.path("title").asText("").trim();
                if (title.isEmpty()) continue;
                String id = j.path("id").asText("");
                String location = j.path("location").asText("").trim();
                String dept = j.path("department").asText(j.path("team").asText("")).trim();
                String url = j.path("jobUrl").asText("").trim();
                String desc = j.path("descriptionPlain").asText("").trim();
                if (desc.isEmpty()) desc = cleanHtmlToPlainText(j.path("descriptionHtml").asText(""));
                if (desc.isEmpty()) desc = title + " at " + queryCompany;

                if (sampled < 5) {
                    sampled++;
                    if (containsWholeTerm(desc.toLowerCase(), queryCompany.toLowerCase())) {
                        companyMentionHits++;
                    }
                }

                listings.add(new LiveJobListing(
                        "ashby-" + id, queryCompany, title, location, dept, "ASHBY", url,
                        truncate(desc, MAX_DESC_CHARS),
                        aiExtractionService.extractSkills(title + "\n" + desc)
                ));
            }
            if (listings.isEmpty()) return null;
            // Short slugs (<4 chars) on Ashby require explicit company mention in postings to prevent collisions
            if (slug.length() < 4 && companyMentionHits == 0) {
                return null;
            }
            return new BoardSnapshot(queryCompany, "ASHBY", listings, Instant.now());
        } catch (Exception e) {
            log.debug("Ashby lookup failed for slug '{}': {}", slug, e.getMessage());
            return null;
        }
    }

    private BoardSnapshot tryLever(String slug, String queryCompany) {
        String encoded = URLEncoder.encode(slug, StandardCharsets.UTF_8);
        String[] bases = {
                "https://api.lever.co/v0/postings/" + encoded + "?mode=json&limit=100",
                "https://api.eu.lever.co/v0/postings/" + encoded + "?mode=json&limit=100"
        };
        for (String endpoint : bases) {
            try {
                HttpResponse<String> resp = getAtsJson(endpoint);
                if (resp == null || resp.statusCode() != 200) continue;

                JsonNode jobsNode = objectMapper.readTree(resp.body());
                if (!jobsNode.isArray() || jobsNode.isEmpty()) continue;

                List<LiveJobListing> listings = new ArrayList<>();
                int companyMentionHits = 0;
                int sampled = 0;
                for (JsonNode j : jobsNode) {
                    String title = j.path("text").asText("").trim();
                    if (title.isEmpty()) continue;
                    String id = j.path("id").asText("");
                    JsonNode cats = j.path("categories");
                    String location = cats.path("location").asText("").trim();
                    String dept = cats.path("department").asText(cats.path("team").asText("")).trim();
                    String url = j.path("hostedUrl").asText("").trim();

                    StringBuilder descSb = new StringBuilder();
                    String plain = j.path("descriptionPlain").asText("").trim();
                    if (!plain.isEmpty()) descSb.append(plain);
                    JsonNode listsNode = j.path("lists");
                    if (listsNode.isArray()) {
                        for (JsonNode li : listsNode) {
                            String heading = li.path("text").asText("").trim();
                            String content = cleanHtmlToPlainText(li.path("content").asText(""));
                            if (!heading.isEmpty() || !content.isEmpty()) {
                                descSb.append("\n\n").append(heading).append("\n").append(content);
                            }
                        }
                    }
                    String addPlain = j.path("additionalPlain").asText("").trim();
                    if (!addPlain.isEmpty()) descSb.append("\n\n").append(addPlain);
                    String desc = descSb.toString().trim();
                    if (desc.isEmpty()) desc = title + " at " + queryCompany;

                    if (sampled < 5) {
                        sampled++;
                        if (containsWholeTerm(desc.toLowerCase(), queryCompany.toLowerCase())) {
                            companyMentionHits++;
                        }
                    }

                    listings.add(new LiveJobListing(
                            "lever-" + id, queryCompany, title, location, dept, "LEVER", url,
                            truncate(desc, MAX_DESC_CHARS),
                            aiExtractionService.extractSkills(title + "\n" + desc)
                    ));
                }
                if (listings.isEmpty()) continue;
                if (slug.length() < 4 && companyMentionHits == 0) continue;
                return new BoardSnapshot(queryCompany, "LEVER", listings, Instant.now());
            } catch (Exception e) {
                log.debug("Lever lookup failed for '{}': {}", endpoint, e.getMessage());
            }
        }
        return null;
    }

    private BoardSnapshot tryWorkable(String slug, String queryCompany) {
        try {
            String encoded = URLEncoder.encode(slug, StandardCharsets.UTF_8);
            HttpResponse<String> resp = getAtsJson("https://apply.workable.com/api/v1/widget/accounts/" + encoded + "?details=true");
            if (resp == null || resp.statusCode() != 200) return null;

            JsonNode root = objectMapper.readTree(resp.body());
            String boardName = root.path("name").asText("").trim();
            if (boardName.isEmpty() || !matchesCompanyNameStrictly(queryCompany, boardName)) {
                return null;
            }
            JsonNode jobsNode = root.path("jobs");
            if (!jobsNode.isArray() || jobsNode.isEmpty()) return null;

            List<LiveJobListing> listings = new ArrayList<>();
            for (JsonNode j : jobsNode) {
                String title = j.path("title").asText("").trim();
                if (title.isEmpty()) continue;
                String id = j.path("shortcode").asText("");
                String city = j.path("city").asText("").trim();
                String country = j.path("country").asText("").trim();
                String location = StreamJoin(city, country);
                String dept = j.path("department").asText("").trim();
                String url = j.path("url").asText("").trim();
                String desc = cleanHtmlToPlainText(j.path("description").asText(""));
                if (desc.isEmpty()) desc = title + " at " + boardName;

                listings.add(new LiveJobListing(
                        "workable-" + id, boardName, title, location, dept, "WORKABLE", url,
                        truncate(desc, MAX_DESC_CHARS),
                        aiExtractionService.extractSkills(title + "\n" + desc)
                ));
            }
            return listings.isEmpty() ? null : new BoardSnapshot(boardName, "WORKABLE", listings, Instant.now());
        } catch (Exception e) {
            log.debug("Workable lookup failed for slug '{}': {}", slug, e.getMessage());
            return null;
        }
    }

    private LiveJobSearchResponse fetchFromDirectUrl(String url, String companyHint, String roleHint) {
        validateSafePublicUrl(url);
        URI uri = URI.create(url);
        String host = uri.getHost().toLowerCase();
        String path = uri.getPath() != null ? uri.getPath() : "";

        // Direct Greenhouse job URL -> hit official JSON API cleanly
        Matcher ghMatcher = Pattern.compile("^/([^/]+)/jobs/(\\d+)").matcher(path);
        if ((host.equals("boards.greenhouse.io") || host.equals("job-boards.greenhouse.io")) && ghMatcher.find()) {
            String slug = ghMatcher.group(1);
            String jobId = ghMatcher.group(2);
            try {
                HttpResponse<String> resp = getAtsJson("https://boards-api.greenhouse.io/v1/boards/" + slug + "/jobs/" + jobId);
                if (resp != null && resp.statusCode() == 200) {
                    JsonNode j = objectMapper.readTree(resp.body());
                    String title = j.path("title").asText(roleHint != null && !roleHint.isBlank() ? roleHint : "Job Posting");
                    String desc = cleanHtmlToPlainText(j.path("content").asText(""));
                    String location = j.path("location").path("name").asText("");
                    String comp = companyHint != null && !companyHint.isBlank() ? companyHint.trim() : slug;
                    LiveJobListing item = new LiveJobListing("gh-" + jobId, comp, title, location, "", "GREENHOUSE", url,
                            truncate(desc, MAX_DESC_CHARS), aiExtractionService.extractSkills(title + "\n" + desc));
                    return new LiveJobSearchResponse(true, comp, title, "GREENHOUSE",
                            "Loaded live job posting directly from Greenhouse.", 1, List.of(item));
                }
            } catch (Exception ignored) {}
        }

        // Direct Lever job URL -> hit official JSON API cleanly
        Matcher leverMatcher = Pattern.compile("^/([^/]+)/([0-9a-fA-F-]+)").matcher(path);
        if ((host.equals("jobs.lever.co") || host.equals("jobs.eu.lever.co")) && leverMatcher.find()) {
            String slug = leverMatcher.group(1);
            String postingId = leverMatcher.group(2);
            String apiHost = host.contains(".eu.") ? "api.eu.lever.co" : "api.lever.co";
            try {
                HttpResponse<String> resp = getAtsJson("https://" + apiHost + "/v0/postings/" + slug + "/" + postingId + "?mode=json");
                if (resp != null && resp.statusCode() == 200) {
                    JsonNode j = objectMapper.readTree(resp.body());
                    String title = j.path("text").asText(roleHint != null && !roleHint.isBlank() ? roleHint : "Job Posting");
                    StringBuilder sb = new StringBuilder(j.path("descriptionPlain").asText(""));
                    for (JsonNode li : j.path("lists")) {
                        sb.append("\n\n").append(li.path("text").asText("")).append("\n").append(cleanHtmlToPlainText(li.path("content").asText("")));
                    }
                    String desc = sb.toString().trim();
                    String comp = companyHint != null && !companyHint.isBlank() ? companyHint.trim() : slug;
                    LiveJobListing item = new LiveJobListing("lever-" + postingId, comp, title,
                            j.path("categories").path("location").asText(""),
                            j.path("categories").path("department").asText(""),
                            "LEVER", url, truncate(desc, MAX_DESC_CHARS), aiExtractionService.extractSkills(title + "\n" + desc));
                    return new LiveJobSearchResponse(true, comp, title, "LEVER",
                            "Loaded live job posting directly from Lever.", 1, List.of(item));
                }
            } catch (Exception ignored) {}
        }

        // Direct Workday job URL -> hit official public CXS detail JSON API cleanly
        Matcher wdHostMatcher = Pattern.compile("^([^.]+)\\.(wd\\d+)\\.myworkdayjobs\\.com$").matcher(host);
        if (wdHostMatcher.matches()) {
            String tenant = wdHostMatcher.group(1);
            String wdHost = wdHostMatcher.group(2);
            String cleanPath = path.replaceFirst("^/[a-zA-Z]{2}-[a-zA-Z]{2}/", "/").replaceFirst("/apply/?$", "");
            Matcher wdPathMatcher = Pattern.compile("^/([^/]+)(/job/.+)$").matcher(cleanPath);
            if (wdPathMatcher.matches()) {
                String site = wdPathMatcher.group(1);
                String externalPath = wdPathMatcher.group(2);
                String comp = (companyHint != null && !companyHint.isBlank()) ? companyHint.trim() : tenant;
                LiveJobListing item = fetchWorkdayJobDetail(tenant, wdHost, site, comp, externalPath, roleHint, "");
                if (item != null) {
                    return new LiveJobSearchResponse(true, item.company(), item.title(), "WORKDAY",
                            "Loaded live job posting directly from Workday.", 1, List.of(item));
                }
            }
        }

        // Generic public job page fetch (with safe redirect checking + JSON-LD JobPosting extraction)
        try {
            String html = fetchPublicPageSafely(url);
            if (html == null || html.isBlank()) {
                return new LiveJobSearchResponse(false, companyHint != null ? companyHint : "", roleHint != null ? roleHint : "",
                        "DIRECT_URL", "Could not read text from that URL (site may block bots or require JS rendering). Paste the JD text directly instead.", 0, List.of());
            }

            String title = extractHtmlTitle(html);
            String desc = extractJsonLdJobDescription(html);
            if (desc.isBlank()) {
                desc = cleanHtmlToPlainText(html);
            }
            if (desc.length() < 40) {
                return new LiveJobSearchResponse(false, companyHint != null ? companyHint : "", roleHint != null ? roleHint : "",
                        "DIRECT_URL", "That career page renders via client-side JavaScript and returned minimal text. Copy-paste the job description text or upload a JD PDF/DOCX instead.", 0, List.of());
            }
            String comp = (companyHint != null && !companyHint.isBlank()) ? companyHint.trim() : host.replaceFirst("^www\\.", "");
            String finalTitle = (roleHint != null && !roleHint.isBlank()) ? roleHint.trim() : (title.isBlank() ? "Fetched Job Posting" : title);
            String trimmedDesc = truncate(desc, MAX_DESC_CHARS);
            LiveJobListing item = new LiveJobListing("url-1", comp, finalTitle, "", "", "DIRECT_URL", url,
                    trimmedDesc, aiExtractionService.extractSkills(finalTitle + "\n" + trimmedDesc));
            return new LiveJobSearchResponse(true, comp, finalTitle, "DIRECT_URL",
                    "Fetched job description from URL (" + item.extractedSkills().size() + " skills detected).", 1, List.of(item));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            return new LiveJobSearchResponse(false, companyHint != null ? companyHint : "", roleHint != null ? roleHint : "",
                    "DIRECT_URL", "Failed to fetch URL: " + ex.getMessage() + ". Paste the JD text directly instead.", 0, List.of());
        }
    }

    private List<LiveJobListing> searchEmployerDatabase(String cleanCompany, String cleanRole) {
        List<JobRequirement> all = jobRequirementRepository.findByActiveTrue();
        if (all == null || all.isEmpty()) return List.of();

        List<LiveJobListing> matched = new ArrayList<>();
        for (JobRequirement jr : all) {
            if (!matchesCompanyNameStrictly(cleanCompany, jr.getCompany())) continue;
            String desc = jr.getRawJobDescription() != null ? jr.getRawJobDescription() : "";
            List<String> skills = jr.getRequiredSkills() != null && !jr.getRequiredSkills().isEmpty()
                    ? jr.getRequiredSkills().stream().map(Skill::getName).distinct().toList()
                    : aiExtractionService.extractSkills(desc);
            matched.add(new LiveJobListing(
                    "db-" + jr.getId(),
                    jr.getCompany(),
                    jr.getJobTitle(),
                    jr.getLocation() != null ? jr.getLocation() : "",
                    jr.getIndustrySector() != null ? jr.getIndustrySector() : "",
                    "EMPLOYER_DATABASE",
                    "/api/jobs/" + jr.getId(),
                    desc,
                    skills
            ));
        }
        if (matched.isEmpty()) return List.of();
        List<LiveJobListing> ranked = rankJobsByRole(matched, cleanRole);
        return ranked.isEmpty() ? matched : ranked;
    }

    private List<LiveJobListing> rankJobsWithAiOrHeuristic(String company, List<LiveJobListing> allJobs, String roleQuery) {
        if (roleQuery == null || roleQuery.isBlank()) {
            return allJobs.stream().limit(MAX_RESULTS).toList();
        }
        if (skillIntelligenceProvider != null) {
            // Shortlist up to 25 candidates so the local 4B model ranks quickly and cleanly
            List<String> expanded = expandRoleTerms(roleQuery);
            List<LiveJobListing> pool = new ArrayList<>();
            allJobs.stream()
                    .map(j -> new ScoredListing(j, scoreTitle(j.title(), roleQuery, expanded)))
                    .sorted(Comparator.comparingInt(ScoredListing::score).reversed())
                    .limit(25)
                    .map(ScoredListing::listing)
                    .forEach(pool::add);

            List<String> titles = pool.stream().map(LiveJobListing::title).toList();
            Optional<SkillIntelligenceProvider.RankedListings> aiRank =
                    skillIntelligenceProvider.rankJobListings(company, roleQuery, titles);
            if (aiRank.isPresent()) {
                return aiRank.get().rankedIndices().stream()
                        .filter(i -> i >= 0 && i < pool.size())
                        .limit(MAX_RESULTS)
                        .map(pool::get)
                        .toList();
            }
        }
        return rankJobsByRole(allJobs, roleQuery);
    }

    List<LiveJobListing> rankJobsByRole(List<LiveJobListing> allJobs, String roleQuery) {
        if (roleQuery == null || roleQuery.isBlank()) {
            return allJobs.stream().limit(MAX_RESULTS).toList();
        }
        List<String> expanded = expandRoleTerms(roleQuery);
        List<ScoredListing> scored = new ArrayList<>();
        for (LiveJobListing job : allJobs) {
            int s = scoreTitle(job.title(), roleQuery, expanded);
            if (s == 0 && job.department() != null && !job.department().isBlank()) {
                s = Math.min(2, scoreTitle(job.department(), roleQuery, expanded));
            }
            if (s >= 2) {
                scored.add(new ScoredListing(job, s));
            }
        }
        scored.sort(Comparator.comparingInt(ScoredListing::score).reversed()
                .thenComparing(sl -> sl.listing().title()));
        return scored.stream().limit(MAX_RESULTS).map(ScoredListing::listing).toList();
    }

    boolean matchesCompanyNameStrictly(String queryCompany, String boardName) {
        if (queryCompany == null || boardName == null) return false;
        String qClean = queryCompany.trim().toLowerCase();
        String bClean = boardName.trim().toLowerCase();
        if (qClean.isEmpty() || bClean.isEmpty()) return false;
        if (qClean.equals(bClean)) return true;

        List<String> qTokens = significantTokens(qClean);
        List<String> bTokens = significantTokens(bClean);
        if (qTokens.isEmpty() || bTokens.isEmpty()) return false;

        String qCompact = String.join("", qTokens);
        String bCompact = String.join("", bTokens);
        if (qCompact.equals(bCompact)) return true;

        // Every significant token in the query must appear as a whole word in the board name
        // (e.g. "Stripe" matches "Stripe, Inc.", "Anthropic" matches "Anthropic PBC",
        // but "TCS" does NOT match "Total Care Services")
        Set<String> bSet = new HashSet<>(bTokens);
        if (bSet.containsAll(qTokens)) return true;

        Set<String> qSet = new HashSet<>(qTokens);
        return qTokens.size() > bTokens.size()
                && bTokens.stream().anyMatch(t -> t.length() >= 4)
                && qSet.containsAll(bTokens);
    }

    List<String> buildSlugCandidates(String company) {
        LinkedHashSet<String> slugs = new LinkedHashSet<>();
        String lower = company.trim().toLowerCase();
        String compact = lower.replaceAll("[^a-z0-9]", "");
        String hyphen = lower.replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (!compact.isEmpty()) slugs.add(compact);
        if (!hyphen.isEmpty()) slugs.add(hyphen);

        List<String> sig = significantTokens(lower);
        if (sig.size() >= 2) {
            String sigCompact = String.join("", sig);
            String sigHyphen = String.join("-", sig);
            slugs.add(sigCompact);
            slugs.add(sigHyphen);
            String last = sig.get(sig.size() - 1);
            if (last.length() >= 5) slugs.add(last);
        }
        return new ArrayList<>(slugs);
    }

    List<String> expandRoleTerms(String cleanRole) {
        LinkedHashSet<String> terms = new LinkedHashSet<>();
        String lower = cleanRole == null ? "" : cleanRole.toLowerCase().trim();
        if (!lower.isEmpty()) terms.add(lower);
        for (String tok : lower.split("[^a-z0-9+#]+")) {
            if (tok.isBlank()) continue;
            if (ROLE_EXPANSIONS.containsKey(tok)) {
                terms.addAll(ROLE_EXPANSIONS.get(tok));
            } else if (tok.length() >= 2) {
                terms.add(tok);
            }
        }
        return new ArrayList<>(terms);
    }

    int scoreTitle(String title, String cleanRole, List<String> expandedTerms) {
        String lowerTitle = title == null ? "" : title.toLowerCase().trim();
        if (lowerTitle.isEmpty()) return 0;

        int score = 0;
        String lowerRole = cleanRole == null ? "" : cleanRole.toLowerCase().trim();
        if (!lowerRole.isEmpty() && containsWholeTerm(lowerTitle, lowerRole)) {
            score += 8;
        }
        for (String term : expandedTerms) {
            if (term.length() < 2 || term.equals(lowerRole)) continue;
            if (containsWholeTerm(lowerTitle, term)) {
                if (term.contains(" ")) {
                    score += 6;
                } else if (GENERIC_ROLE_WORDS.contains(term)) {
                    score += 1;
                } else {
                    score += 3;
                }
            }
        }
        return score;
    }

    String cleanHtmlToPlainText(String raw) {
        if (raw == null || raw.isBlank()) return "";
        // Unescape twice to handle Greenhouse HTML-escaped HTML (&lt;p&gt;...&lt;/p&gt;)
        String s = unescapeHtml(unescapeHtml(raw));
        s = s.replaceAll("(?is)<script[^>]*>.*?</script>", " ");
        s = s.replaceAll("(?is)<style[^>]*>.*?</style>", " ");
        s = s.replaceAll("(?i)<(br|/p|/div|/li|/h[1-6]|/tr)[^>]*>", "\n");
        s = s.replaceAll("(?i)<li[^>]*>", "\n- ");
        s = s.replaceAll("<[^>]+>", " ");
        s = unescapeHtml(s);
        s = s.replaceAll("[ \\t\\x0B\\f\\r]+", " ");
        s = s.replaceAll("\\n\\s*\\n+", "\n\n");
        return s.trim();
    }

    void validateSafePublicUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Job URL cannot be empty.");
        }
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid job URL syntax.");
        }
        String scheme = uri.getScheme();
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
            throw new IllegalArgumentException("Job URL must start with https:// or http://");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Job URL must include a valid host.");
        }
        String lowerHost = host.toLowerCase();
        if (lowerHost.equals("localhost") || lowerHost.endsWith(".local") || lowerHost.endsWith(".internal")
                || lowerHost.equals("metadata.google.internal") || lowerHost.equals("169.254.169.254")) {
            throw new IllegalArgumentException("Job URL host blocked by SSRF protection.");
        }
        try {
            for (InetAddress addr : InetAddress.getAllByName(host)) {
                if (isBlockedAddress(addr)) {
                    throw new IllegalArgumentException("Private or loopback job URL address blocked by SSRF protection.");
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Could not resolve job URL host.");
        }
    }

    private boolean isBlockedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
            return true;
        }
        byte[] raw = addr.getAddress();
        if (raw.length == 4) {
            int b0 = raw[0] & 0xFF;
            int b1 = raw[1] & 0xFF;
            if (b0 == 0 || (b0 == 100 && b1 >= 64 && b1 <= 127)) return true;
        } else if (raw.length == 16) {
            int b0 = raw[0] & 0xFF;
            if ((b0 & 0xFE) == 0xFC) return true;
        }
        return false;
    }

    private String fetchPublicPageSafely(String startUrl) throws Exception {
        String current = startUrl;
        for (int hop = 0; hop < 3; hop++) {
            validateSafePublicUrl(current);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(current))
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/html,application/json;q=0.9,*/*;q=0.8")
                    .GET()
                    .build();
            HttpResponse<String> resp = safeUrlClient.send(req, HttpResponse.BodyHandlers.ofString());
            int status = resp.statusCode();
            if (status >= 300 && status < 400) {
                Optional<String> loc = resp.headers().firstValue("location");
                if (loc.isEmpty()) return null;
                current = URI.create(current).resolve(loc.get()).toString();
                continue;
            }
            return (status >= 200 && status < 300) ? resp.body() : null;
        }
        return null;
    }

    WorkdayBoard resolveWorkdayBoard(String cleanCompany) {
        String key = normalizeCompact(cleanCompany);
        if (key.isEmpty()) return null;
        return WORKDAY_BOARDS.get(key);
    }

    private LiveJobSearchResponse searchWorkdayBoard(WorkdayBoard board, String cleanRole) {
        try {
            String baseUrl = String.format("https://%s.%s.myworkdayjobs.com/wday/cxs/%s/%s",
                    board.tenant(), board.wdHost(), board.tenant(), board.site());
            String searchUrl = baseUrl + "/jobs";
            String queryText = cleanRole != null ? cleanRole.trim() : "";

            JsonNode listRoot = postWorkdaySearch(searchUrl, queryText);
            boolean usedFallbackQuery = false;
            if (listRoot == null || !listRoot.path("jobPostings").isArray() || listRoot.path("jobPostings").isEmpty()) {
                if (!queryText.isEmpty()) {
                    listRoot = postWorkdaySearch(searchUrl, "");
                    usedFallbackQuery = true;
                }
            }
            if (listRoot == null || !listRoot.path("jobPostings").isArray() || listRoot.path("jobPostings").isEmpty()) {
                return null;
            }

            int total = listRoot.path("total").asInt(listRoot.path("jobPostings").size());
            JsonNode postings = listRoot.path("jobPostings");
            List<JsonNode> candidates = new ArrayList<>();
            for (JsonNode p : postings) {
                if (!p.path("title").asText("").isBlank() && !p.path("externalPath").asText("").isBlank()) {
                    candidates.add(p);
                }
            }
            if (candidates.isEmpty()) return null;

            // Let fine-tuned skillloop rank the Workday titles if we have a role query
            List<JsonNode> chosen = candidates;
            if (!queryText.isEmpty() && skillIntelligenceProvider != null) {
                List<String> titles = candidates.stream().map(n -> n.path("title").asText("")).toList();
                Optional<SkillIntelligenceProvider.RankedListings> aiRank =
                        skillIntelligenceProvider.rankJobListings(board.displayName(), queryText, titles);
                if (aiRank.isPresent() && !aiRank.get().rankedIndices().isEmpty()) {
                    chosen = aiRank.get().rankedIndices().stream()
                            .filter(i -> i >= 0 && i < candidates.size())
                            .map(candidates::get)
                            .toList();
                }
            }

            List<LiveJobListing> listings = new ArrayList<>();
            int maxFetch = Math.min(6, chosen.size());
            for (int i = 0; i < maxFetch; i++) {
                JsonNode p = chosen.get(i);
                String title = p.path("title").asText("").trim();
                String extPath = p.path("externalPath").asText("").trim();
                String loc = p.path("locationsText").asText("").trim();
                LiveJobListing detail = fetchWorkdayJobDetail(
                        board.tenant(), board.wdHost(), board.site(), board.displayName(), extPath, title, loc);
                if (detail != null) {
                    listings.add(detail);
                }
            }
            if (listings.isEmpty()) return null;

            String msg = usedFallbackQuery
                    ? String.format("Scanned %d live openings at %s (WORKDAY), none matched '%s' directly. Showing %d current openings.",
                            total, board.displayName(), queryText, listings.size())
                    : String.format("Found %d matching live opening(s) out of %d at %s via WORKDAY. Select a listing below to load its full JD.",
                            listings.size(), total, board.displayName());
            return new LiveJobSearchResponse(true, board.displayName(), queryText, "WORKDAY", msg, total, listings);
        } catch (Exception e) {
            log.warn("Workday search failed for '{}': {}", board.displayName(), e.getMessage());
            return null;
        }
    }

    private JsonNode postWorkdaySearch(String searchUrl, String searchText) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("appliedFacets", Map.of());
        payload.put("limit", 20);
        payload.put("offset", 0);
        payload.put("searchText", searchText != null ? searchText : "");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(searchUrl))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> resp = atsHttpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) return null;
        return objectMapper.readTree(resp.body());
    }

    private LiveJobListing fetchWorkdayJobDetail(
            String tenant, String wdHost, String site, String companyDisplay,
            String externalPath, String fallbackTitle, String fallbackLocation) {
        try {
            String apiUrl = String.format("https://%s.%s.myworkdayjobs.com/wday/cxs/%s/%s%s",
                    tenant, wdHost, tenant, site, externalPath);
            HttpResponse<String> resp = getAtsJson(apiUrl);
            if (resp == null || resp.statusCode() != 200) return null;

            JsonNode info = objectMapper.readTree(resp.body()).path("jobPostingInfo");
            if (info.isMissingNode()) return null;

            String title = info.path("title").asText(fallbackTitle != null ? fallbackTitle : "Job Posting").trim();
            String location = info.path("location").asText(fallbackLocation != null ? fallbackLocation : "").trim();
            String desc = cleanHtmlToPlainText(info.path("jobDescription").asText(""));
            if (desc.isEmpty()) desc = title + " at " + companyDisplay;
            String publicUrl = info.path("externalUrl").asText("").trim();
            if (publicUrl.isEmpty()) {
                publicUrl = String.format("https://%s.%s.myworkdayjobs.com/en-US/%s%s", tenant, wdHost, site, externalPath);
            }
            String reqId = info.path("jobReqId").asText(Integer.toHexString(externalPath.hashCode()));
            String trimmed = truncate(desc, MAX_DESC_CHARS);
            return new LiveJobListing(
                    "wd-" + reqId, companyDisplay, title, location, "", "WORKDAY", publicUrl,
                    trimmed, aiExtractionService.extractSkills(title + "\n" + trimmed)
            );
        } catch (Exception e) {
            log.debug("Workday job detail fetch failed for '{}': {}", externalPath, e.getMessage());
            return null;
        }
    }

    private HttpResponse<String> getAtsJson(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(7))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .GET()
                .build();
        return atsHttpClient.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private String extractJsonLdJobDescription(String html) {
        Pattern p = Pattern.compile("(?is)<script[^>]*type=[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>");
        Matcher m = p.matcher(html);
        while (m.find()) {
            try {
                JsonNode node = objectMapper.readTree(m.group(1).trim());
                JsonNode jobNode = findJobPostingNode(node);
                if (jobNode != null) {
                    String desc = cleanHtmlToPlainText(jobNode.path("description").asText(""));
                    if (!desc.isBlank()) return desc;
                }
            } catch (Exception ignored) {}
        }
        return "";
    }

    private JsonNode findJobPostingNode(JsonNode node) {
        if (node == null) return null;
        if (node.isArray()) {
            for (JsonNode child : node) {
                JsonNode found = findJobPostingNode(child);
                if (found != null) return found;
            }
        } else if (node.isObject()) {
            if ("JobPosting".equalsIgnoreCase(node.path("@type").asText(""))) return node;
            if (node.has("@graph")) return findJobPostingNode(node.get("@graph"));
        }
        return null;
    }

    private String extractHtmlTitle(String html) {
        Matcher m = Pattern.compile("(?is)<title[^>]*>(.*?)</title>").matcher(html);
        return m.find() ? unescapeHtml(m.group(1)).replaceAll("\\s+", " ").trim() : "";
    }

    private String unescapeHtml(String s) {
        return s.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&nbsp;", " ")
                .replace("&rsquo;", "'")
                .replace("&lsquo;", "'")
                .replace("&rdquo;", "\"")
                .replace("&ldquo;", "\"")
                .replace("&mdash;", " - ")
                .replace("&ndash;", "-");
    }

    private List<String> significantTokens(String lower) {
        return Arrays.stream(lower.split("[^a-z0-9]+"))
                .filter(t -> !t.isBlank() && !LEGAL_SUFFIXES.contains(t))
                .toList();
    }

    private String normalizeCompact(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    private boolean containsWholeTerm(String haystack, String term) {
        Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term) + "(?![a-z0-9])");
        return p.matcher(haystack).find();
    }

    private String StreamJoin(String a, String b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a + ", " + b;
    }

    private String truncate(String val, int maxLen) {
        return (val == null || val.length() <= maxLen) ? val : val.substring(0, maxLen);
    }
}