package com.skillloop.skills;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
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

    private static final Set<String> GENERIC_ROLE_WORDS = Set.of(
            "engineer", "developer", "senior", "junior", "staff", "lead", "principal",
            "manager", "associate", "intern", "specialist", "consultant", "analyst",
            "architect", "director", "head", "member", "technical", "trainee"
    );

    private static final Set<String> COMPANY_STOP_SUFFIXES = Set.of(
            "inc", "ltd", "llc", "corp", "corporation", "pvt", "private", "limited",
            "technologies", "technology", "solutions", "group", "holdings", "co", "company"
    );

    private static final Map<String, List<String>> ROLE_ABBREVIATIONS = Map.ofEntries(
            Map.entry("swe", List.of("software engineer", "software developer", "software")),
            Map.entry("sde", List.of("software engineer", "software developer", "software")),
            Map.entry("sde1", List.of("software engineer", "junior software developer")),
            Map.entry("sde2", List.of("senior software engineer", "software engineer")),
            Map.entry("be", List.of("backend engineer", "back-end engineer", "backend")),
            Map.entry("fe", List.of("frontend engineer", "front-end engineer", "frontend")),
            Map.entry("ml", List.of("machine learning", "ml engineer")),
            Map.entry("mle", List.of("machine learning engineer", "machine learning")),
            Map.entry("ai", List.of("ai engineer", "machine learning", "research engineer")),
            Map.entry("ds", List.of("data scientist", "data science")),
            Map.entry("de", List.of("data engineer", "etl developer")),
            Map.entry("da", List.of("data analyst", "business intelligence")),
            Map.entry("sre", List.of("site reliability", "devops", "platform engineer")),
            Map.entry("qa", List.of("quality assurance", "test automation", "sdet")),
            Map.entry("sdet", List.of("test automation", "qa automation", "software test")),
            Map.entry("dba", List.of("database administrator", "database engineer")),
            Map.entry("pm", List.of("product manager")),
            Map.entry("tpm", List.of("technical product manager", "product manager")),
            Map.entry("ba", List.of("business analyst", "systems analyst")),
            Map.entry("ux", List.of("ui/ux", "product designer", "user research")),
            Map.entry("ui", List.of("ui/ux", "product designer", "frontend"))
    );

    public record OccupationProfile(
            String id,
            String canonicalTitle,
            String domain,
            List<String> aliases,
            List<String> coreSkills,
            List<String> juniorSkills,
            List<String> seniorSkills
    ) {}

    public record CompanyRoleIntelResult(
            String company,
            String role,
            String sourceType,
            String sourceUrl,
            String fetchedSummary,
            List<String> requiredSkills,
            String jobDescriptionText
    ) {}

    private record CachedIntel(CompanyRoleIntelResult result, Instant cachedAt) {}
    private record ScoredOccupation(OccupationProfile profile, int score) {}

    private final AiSkillExtractionService aiExtractionService;
    private final JobRequirementRepository jobRequirementRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<OccupationProfile> ontology;
    private final Map<String, CachedIntel> cache = new ConcurrentHashMap<>();

    public CompanyRoleIntelService(
            AiSkillExtractionService aiExtractionService,
            JobRequirementRepository jobRequirementRepository) {
        this.aiExtractionService = aiExtractionService;
        this.jobRequirementRepository = jobRequirementRepository;
        this.ontology = loadOfflineOntology();
    }

    @Transactional(readOnly = true)
    public CompanyRoleIntelResult fetchCompanyRoleRequirements(String company, String role) {
        String cleanCompany = company == null ? "" : company.trim();
        String cleanRole = role == null ? "" : role.trim();
        String cacheKey = (cleanCompany + "|" + cleanRole).toLowerCase();

        CachedIntel cached = cache.get(cacheKey);
        if (cached != null && Instant.now().minusSeconds(CACHE_TTL_SECONDS).isBefore(cached.cachedAt())) {
            return cached.result();
        }

        CompanyRoleIntelResult result = resolveLocally(cleanCompany, cleanRole);
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            cache.clear();
        }
        cache.put(cacheKey, new CachedIntel(result, Instant.now()));
        return result;
    }

    private CompanyRoleIntelResult resolveLocally(String cleanCompany, String cleanRole) {
        List<String> expandedTerms = expandRoleTerms(cleanRole);

        // Layer 1: Local Employer JobRequirement database (algorithmic company + word-boundary role match)
        CompanyRoleIntelResult dbMatch = tryEmployerDatabase(cleanCompany, cleanRole, expandedTerms);
        if (dbMatch != null) {
            return dbMatch;
        }

        // Layer 2 & 3: Offline O*NET/ESCO occupation ontology + compositional tech & seniority synthesis
        return resolveFromLocalTaxonomy(cleanCompany, cleanRole, expandedTerms);
    }

    private CompanyRoleIntelResult tryEmployerDatabase(String cleanCompany, String cleanRole, List<String> expandedTerms) {
        List<JobRequirement> candidates = new ArrayList<>();
        if (!cleanCompany.isEmpty()) {
            List<JobRequirement> exact = jobRequirementRepository.findByCompanyIgnoreCase(cleanCompany);
            if (exact != null) candidates.addAll(exact);
        }
        if (candidates.isEmpty()) {
            List<JobRequirement> all = jobRequirementRepository.findAll();
            if (all != null) {
                for (JobRequirement jr : all) {
                    if (matchesCompanyAlgorithmically(cleanCompany, jr.getCompany())) {
                        candidates.add(jr);
                    }
                }
            }
        }

        JobRequirement best = null;
        int bestScore = 0;
        for (JobRequirement jr : candidates) {
            int score = scoreTitle(jr.getJobTitle(), cleanRole, expandedTerms);
            if (score >= MIN_TITLE_MATCH_SCORE && score > bestScore) {
                bestScore = score;
                best = jr;
            }
        }
        if (best == null) return null;

        List<String> skills = best.getRequiredSkills() != null
                ? best.getRequiredSkills().stream().map(Skill::getName).distinct().collect(Collectors.toList())
                : new ArrayList<>();
        if (skills.isEmpty() && best.getRawJobDescription() != null) {
            skills = aiExtractionService.extractSkills(best.getRawJobDescription());
        }
        return new CompanyRoleIntelResult(
                best.getCompany(),
                best.getJobTitle(),
                "EMPLOYER_DATABASE",
                "/api/jobs/" + best.getId(),
                String.format("Matched verified employer posting in SkillLoop DB for '%s' at %s (%d skills).",
                        best.getJobTitle(), best.getCompany(), skills.size()),
                skills,
                best.getRawJobDescription() != null ? best.getRawJobDescription()
                        : String.format("%s - %s\nRequired Skills: %s", best.getJobTitle(), best.getCompany(), String.join(", ", skills))
        );
    }

    private CompanyRoleIntelResult resolveFromLocalTaxonomy(String cleanCompany, String cleanRole, List<String> expandedTerms) {
        // 1. Explicit technologies named directly in the role query (e.g., "Senior Rust Kubernetes Engineer")
        List<String> explicitSkills = new ArrayList<>(aiExtractionService.extractSkills(cleanRole));
        if (containsWholeTerm(cleanRole.toLowerCase(), "rust")) explicitSkills.add("Rust");
        if (containsWholeTerm(cleanRole.toLowerCase(), "kotlin")) explicitSkills.add("Kotlin");
        if (containsWholeTerm(cleanRole.toLowerCase(), "golang") || containsWholeTerm(cleanRole.toLowerCase(), "go")) {
            if (cleanRole.toLowerCase().contains("golang") || cleanRole.toLowerCase().matches(".*\\bgo\\s+(developer|engineer|backend)\\b.*")) {
                explicitSkills.add("Go");
            }
        }

        // 2. Score all bundled occupation families using word-boundary overlap
        List<ScoredOccupation> ranked = new ArrayList<>();
        for (OccupationProfile occ : ontology) {
            int score = scoreOccupation(occ, cleanRole, expandedTerms);
            if (score > 0) {
                ranked.add(new ScoredOccupation(occ, score));
            }
        }
        ranked.sort(Comparator.comparingInt(ScoredOccupation::score).reversed());

        // Default to Software Engineer if role is completely generic, else pick top 1 (or blend top 2 for hybrid titles)
        List<OccupationProfile> selected = new ArrayList<>();
        if (ranked.isEmpty()) {
            ontology.stream().filter(o -> "software-engineer".equals(o.id())).findFirst().ifPresent(selected::add);
        } else {
            selected.add(ranked.get(0).profile());
            if (ranked.size() > 1 && ranked.get(1).score() >= Math.max(4, ranked.get(0).score() - 2)) {
                selected.add(ranked.get(1).profile());
            }
        }

        // 3. Detect seniority modifier
        String seniority = detectSeniority(cleanRole);

        // 4. Compose final deduplicated skill list (explicit skills first, then occupation core + seniority skills)
        LinkedHashMap<String, String> merged = new LinkedHashMap<>();
        for (String s : explicitSkills) addSkillUnique(merged, s);

        for (int i = 0; i < selected.size(); i++) {
            OccupationProfile occ = selected.get(i);
            List<String> base = i == 0 ? occ.coreSkills() : occ.coreSkills().stream().limit(4).toList();
            for (String s : base) addSkillUnique(merged, s);
            if ("SENIOR".equals(seniority) && occ.seniorSkills() != null) {
                for (String s : occ.seniorSkills().stream().limit(i == 0 ? 4 : 2).toList()) {
                    addSkillUnique(merged, s);
                }
            } else if ("JUNIOR".equals(seniority) && occ.juniorSkills() != null) {
                for (String s : occ.juniorSkills()) {
                    addSkillUnique(merged, s);
                }
            }
        }

        List<String> finalSkills = merged.values().stream().limit(12).toList();
        if (finalSkills.isEmpty()) {
            finalSkills = List.of("Problem Solving", "Git", "SQL", "Communication");
        }

        String matchedProfilesLabel = selected.stream()
                .map(OccupationProfile::canonicalTitle)
                .collect(Collectors.joining(" + "));
        String displayCompany = cleanCompany.isEmpty() ? "Target Organization" : cleanCompany;
        String displayRole = cleanRole.isEmpty() ? matchedProfilesLabel : cleanRole;

        String summary = String.format(
                "Resolved locally via offline O*NET/ESCO role ontology [%s | %s level] for '%s' at %s (%d skills; zero external API calls). Paste an exact JD below for 1-to-1 posting checks.",
                matchedProfilesLabel, seniority, displayRole, displayCompany, finalSkills.size());

        String jdText = String.format(
                "%s - %s\nOntology Match: %s (%s)\nRequired Skills: %s\n\nTip: Paste any company-specific job description here to evaluate exact role wording.",
                displayRole, displayCompany, matchedProfilesLabel, seniority, String.join(", ", finalSkills));

        return new CompanyRoleIntelResult(
                displayCompany,
                displayRole,
                "LOCAL_TAXONOMY_ENGINE (O*NET/ESCO)",
                "",
                summary,
                finalSkills,
                jdText
        );
    }

    boolean matchesCompanyAlgorithmically(String queryCompany, String dbCompany) {
        if (queryCompany == null || dbCompany == null) return false;
        String qClean = queryCompany.trim().toLowerCase();
        String dClean = dbCompany.trim().toLowerCase();
        if (qClean.isEmpty() || dClean.isEmpty()) return false;
        if (qClean.equals(dClean)) return true;

        List<String> qTokens = significantCompanyTokens(qClean);
        List<String> dTokens = significantCompanyTokens(dClean);
        if (qTokens.isEmpty() || dTokens.isEmpty()) return false;

        String qCompact = String.join("", qTokens);
        String dCompact = String.join("", dTokens);
        if (qCompact.equals(dCompact)) return true;

        // Algorithmic acronym match (e.g., "TCS" <-> "Tata Consultancy Services")
        if (qTokens.size() == 1 && qCompact.length() >= 2 && qCompact.length() <= 6 && dTokens.size() >= 2) {
            if (buildInitials(dTokens).equals(qCompact)) return true;
        }
        if (dTokens.size() == 1 && dCompact.length() >= 2 && dCompact.length() <= 6 && qTokens.size() >= 2) {
            if (buildInitials(qTokens).equals(dCompact)) return true;
        }

        // Whole-token containment for multi-word brand variants (e.g., "Google DeepMind" <-> "DeepMind")
        List<String> shorter = qTokens.size() <= dTokens.size() ? qTokens : dTokens;
        Set<String> longer = new HashSet<>(qTokens.size() <= dTokens.size() ? dTokens : qTokens);
        boolean hasSubstantialToken = shorter.stream().anyMatch(t -> t.length() >= 4);
        return hasSubstantialToken && longer.containsAll(shorter);
    }

    private List<String> significantCompanyTokens(String lower) {
        return Arrays.stream(lower.split("[^a-z0-9]+"))
                .filter(t -> !t.isBlank() && !COMPANY_STOP_SUFFIXES.contains(t))
                .toList();
    }

    private String buildInitials(List<String> tokens) {
        StringBuilder sb = new StringBuilder();
        for (String t : tokens) {
            if (!t.isEmpty()) sb.append(t.charAt(0));
        }
        return sb.toString();
    }

    private int scoreOccupation(OccupationProfile occ, String cleanRole, List<String> expandedTerms) {
        int score = 0;
        String lowerRole = cleanRole == null ? "" : cleanRole.toLowerCase().trim();
        String canonicalLower = occ.canonicalTitle().toLowerCase();

        if (!lowerRole.isEmpty() && (canonicalLower.equals(lowerRole) || containsWholeTerm(lowerRole, canonicalLower))) {
            score += 12;
        }

        if (occ.aliases() != null) {
            for (String alias : occ.aliases()) {
                String a = alias.toLowerCase();
                if (!lowerRole.isEmpty() && (lowerRole.equals(a) || containsWholeTerm(lowerRole, a))) {
                    score += a.contains(" ") ? 10 : 8;
                }
                for (String term : expandedTerms) {
                    if (term.equals(a)) {
                        score += a.contains(" ") ? 7 : 5;
                    } else if (a.contains(" ") && containsWholeTerm(a, term) && !GENERIC_ROLE_WORDS.contains(term)) {
                        score += 2;
                    }
                }
            }
        }

        for (String term : expandedTerms) {
            if (term.length() < 2) continue;
            if (containsWholeTerm(canonicalLower, term)) {
                score += term.contains(" ") ? 6 : (GENERIC_ROLE_WORDS.contains(term) ? 1 : 4);
            }
        }

        if (occ.coreSkills() != null && !lowerRole.isEmpty()) {
            for (String sk : occ.coreSkills()) {
                String skLower = sk.toLowerCase();
                if (skLower.length() >= 3 && containsWholeTerm(lowerRole, skLower)) {
                    score += 4;
                }
            }
        }
        return score;
    }

    List<String> expandRoleTerms(String cleanRole) {
        LinkedHashSet<String> terms = new LinkedHashSet<>();
        String lower = cleanRole == null ? "" : cleanRole.toLowerCase().trim();
        if (!lower.isEmpty()) {
            terms.add(lower);
        }
        for (String tok : lower.split("[^a-z0-9+#]+")) {
            if (tok.isBlank()) continue;
            if (ROLE_ABBREVIATIONS.containsKey(tok)) {
                terms.addAll(ROLE_ABBREVIATIONS.get(tok));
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
            score += 6;
        }
        for (String term : expandedTerms) {
            if (term.length() < 2 || term.equals(lowerRole)) continue;
            if (containsWholeTerm(lowerTitle, term)) {
                if (term.contains(" ")) {
                    score += 5;
                } else if (GENERIC_ROLE_WORDS.contains(term)) {
                    score += 1;
                } else {
                    score += 3;
                }
            }
        }
        return score;
    }

    String detectSeniority(String cleanRole) {
        String lower = cleanRole == null ? "" : cleanRole.toLowerCase();
        if (lower.matches(".*\\b(intern|internship|junior|jr|entry|fresher|graduate|trainee|sde1|l3|associate)\\b.*")) {
            return "JUNIOR";
        }
        if (lower.matches(".*\\b(senior|sr|staff|principal|lead|architect|manager|director|head|sde2|sde3|l5|l6|distinguished)\\b.*")) {
            return "SENIOR";
        }
        return "MID";
    }

    private boolean containsWholeTerm(String haystack, String term) {
        Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term) + "(?![a-z0-9])");
        return p.matcher(haystack).find();
    }

    private void addSkillUnique(LinkedHashMap<String, String> map, String skill) {
        if (skill == null || skill.isBlank()) return;
        String key = skill.trim().toLowerCase();
        map.putIfAbsent(key, skill.trim());
    }

    private List<OccupationProfile> loadOfflineOntology() {
        try {
            ClassPathResource res = new ClassPathResource("taxonomy/role_skill_ontology.json");
            try (InputStream is = res.getInputStream()) {
                List<OccupationProfile> loaded = objectMapper.readValue(is, new TypeReference<List<OccupationProfile>>() {});
                log.info("Loaded {} offline O*NET/ESCO occupation profiles for zero-API role intelligence.", loaded.size());
                return loaded;
            }
        } catch (Exception e) {
            log.warn("Could not load taxonomy/role_skill_ontology.json, using minimal fallback: {}", e.getMessage());
            return List.of(new OccupationProfile(
                    "software-engineer", "Software Engineer", "Engineering",
                    List.of("swe", "sde", "developer"),
                    List.of("Java", "Python", "SQL", "REST API", "Git", "Docker", "Linux"),
                    List.of("Git", "SQL", "Problem Solving"),
                    List.of("System Design", "CI/CD", "Microservices")
            ));
        }
    }
}