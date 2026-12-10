package com.skillloop.skills;

import com.skillloop.claims.SkillClaim;
import java.time.LocalDateTime;
import java.util.List;

public interface SkillIntelligenceProvider {

    record ExtractedSkillFact(
            String skill,
            String evidenceQuote,
            double confidence
    ) {}

    record ExtractionResult(
            List<ExtractedSkillFact> claims,
            String modelName,
            String promptVersion,
            LocalDateTime extractedAt
    ) {}

    record RoleRequirements(
            List<String> required,
            List<String> preferred,
            String proficiency,
            int experienceYears,
            String modelName,
            String promptVersion
    ) {}

    record GapExplanation(
            String explanation,
            String modelName,
            String promptVersion
    ) {}

    ExtractionResult extractFromResume(String text);

    RoleRequirements parseRole(String jobDescription);

    GapExplanation explainGap(List<SkillClaim> claims, RoleRequirements role);
}
