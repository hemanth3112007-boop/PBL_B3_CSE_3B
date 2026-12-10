package com.skillloop.skills;

import com.skillloop.claims.SkillClaim;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class HeuristicSkillIntelligenceProvider implements SkillIntelligenceProvider {

    private final AiSkillExtractionService extractionService;

    public HeuristicSkillIntelligenceProvider(AiSkillExtractionService extractionService) {
        this.extractionService = extractionService;
    }

    @Override
    public ExtractionResult extractFromResume(String text) {
        List<String> skills = extractionService.extractSkills(text);
        List<ExtractedSkillFact> facts = skills.stream()
                .map(s -> new ExtractedSkillFact(s, "Matched keyword in resume text: " + s, 0.78))
                .toList();
        return new ExtractionResult(facts, "heuristic-regex-v1", "1.0", LocalDateTime.now());
    }

    @Override
    public RoleRequirements parseRole(String jobDescription) {
        List<String> skills = extractionService.extractSkills(jobDescription);
        return new RoleRequirements(skills, List.of(), "INTERMEDIATE", 0, "heuristic-regex-v1", "1.0");
    }

    @Override
    public GapExplanation explainGap(List<SkillClaim> claims, RoleRequirements role) {
        int have = claims != null ? claims.size() : 0;
        int need = role != null && role.required() != null ? role.required().size() : 0;
        String msg = String.format("Deterministic comparison: %d active employee claims compared against %d required role skills.", have, need);
        return new GapExplanation(msg, "heuristic-regex-v1", "1.0");
    }
}
