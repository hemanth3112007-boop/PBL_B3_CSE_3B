package com.skillloop.skills;

import com.skillloop.auth.User;
import com.skillloop.claims.ClaimAndVerificationService;
import com.skillloop.common.ApiResponse;
import com.skillloop.training.Trainee;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@RestController
@RequestMapping("/api/skills")
@Tag(name = "Skills Catalog", description = "Manage taxonomy of industry skills and skills mapped to training courses")
public class SkillController {

    private final SkillService skillService;
    private final AiSkillExtractionService aiExtractionService;
    private final SkillIntelligenceProvider skillIntelligenceProvider;
    private final ClaimAndVerificationService claimService;
    private final ResumeRecordRepository resumeRecordRepository;
    private final LiveJobListingService liveJobListingService;

    public SkillController(
            SkillService skillService,
            AiSkillExtractionService aiExtractionService,
            SkillIntelligenceProvider skillIntelligenceProvider,
            ClaimAndVerificationService claimService,
            ResumeRecordRepository resumeRecordRepository,
            LiveJobListingService liveJobListingService) {
        this.skillService = skillService;
        this.aiExtractionService = aiExtractionService;
        this.skillIntelligenceProvider = skillIntelligenceProvider;
        this.claimService = claimService;
        this.resumeRecordRepository = resumeRecordRepository;
        this.liveJobListingService = liveJobListingService;
    }

    @GetMapping
    @Operation(summary = "Get list of all registered skills in the taxonomy")
    public ResponseEntity<ApiResponse<List<Skill>>> getAllSkills(@RequestParam(required = false) String search) {
        List<Skill> list = (search != null && !search.isBlank())
                ? skillService.searchSkills(search)
                : skillService.getAllSkills();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Register a new skill into the taxonomy (STAFF or ADMIN only)")
    public ResponseEntity<ApiResponse<Skill>> createSkill(@Valid @RequestBody SkillDtos.CreateSkillRequest request) {
        Skill created = skillService.createSkill(request);
        return ResponseEntity.ok(ApiResponse.ok("Skill registered successfully", created));
    }

    @GetMapping("/course/{courseId}")
    @Operation(summary = "Get skills taught in a specific course along with proficiency levels and allocated hours")
    public ResponseEntity<ApiResponse<List<CourseSkill>>> getCourseSkills(@PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.ok(skillService.getCourseSkills(courseId)));
    }

    @PostMapping("/course/{courseId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Map a skill to a course curriculum (STAFF or ADMIN only)")
    public ResponseEntity<ApiResponse<CourseSkill>> addSkillToCourse(
            @PathVariable Long courseId,
            @Valid @RequestBody SkillDtos.AddCourseSkillRequest request) {
        CourseSkill cs = skillService.addSkillToCourse(courseId, request);
        return ResponseEntity.ok(ApiResponse.ok("Skill mapped to course", cs));
    }

    @DeleteMapping("/course/{courseId}/skill/{skillId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Remove a skill mapping from a course (STAFF or ADMIN only)")
    public ResponseEntity<ApiResponse<Void>> removeSkillFromCourse(@PathVariable Long courseId, @PathVariable Long skillId) {
        skillService.removeSkillFromCourse(courseId, skillId);
        return ResponseEntity.ok(ApiResponse.ok("Skill unmapped from course", null));
    }

    @PostMapping("/extract")
    @Operation(summary = "AI-assisted extraction of skills from raw job description or text")
    public ResponseEntity<ApiResponse<SkillDtos.ExtractSkillsResponse>> extractSkills(@Valid @RequestBody SkillDtos.ExtractSkillsRequest request) {
        SkillIntelligenceProvider.RoleRequirements parsed = skillIntelligenceProvider.parseRole(request.getText());
        List<String> extracted = parsed != null && parsed.required() != null
                ? parsed.required().stream().filter(s -> s != null && !s.isBlank()).distinct().toList()
                : List.of();
        String model = parsed != null ? parsed.modelName() : "heuristic-regex-v1";
        String ver = parsed != null ? parsed.promptVersion() : "1.0";
        String summary = String.format("Identified %d required skills via %s (%s)", extracted.size(), model, ver);
        return ResponseEntity.ok(ApiResponse.ok(new SkillDtos.ExtractSkillsResponse(extracted, summary)));
    }

    @PostMapping(value = "/extract-resume", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload and parse a resume (PDF, DOCX, TXT, MD) to extract skills, save to profile, check quality, and compare against a job description")
    public ResponseEntity<ApiResponse<SkillDtos.ResumeCheckResponse>> extractAndCheckResume(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "resumeText", required = false) String resumeText,
            @RequestParam(value = "jobDescription", required = false) String jobDescription,
            @RequestParam(value = "persist", defaultValue = "true") boolean persist,
            Authentication authentication) {

        String fileName = "pasted-resume.txt";
        String content = "";

        try {
            if (file != null && !file.isEmpty()) {
                fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "uploaded-resume";
                String lowerName = fileName.toLowerCase();
                if (lowerName.endsWith(".pdf")) {
                    try (PDDocument document = Loader.loadPDF(file.getBytes())) {
                        PDFTextStripper stripper = new PDFTextStripper();
                        content = stripper.getText(document);
                    }
                } else if (lowerName.endsWith(".docx")) {
                    content = extractTextFromDocx(file.getBytes());
                } else {
                    content = new String(file.getBytes(), StandardCharsets.UTF_8);
                }
            } else if (resumeText != null && !resumeText.isBlank()) {
                content = resumeText;
            } else {
                return ResponseEntity.badRequest().body(ApiResponse.error("Please upload a resume file (.pdf, .txt, .md) or paste resume text."));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Could not parse resume file: " + e.getMessage()));
        }

        if (content.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("No readable text found in the uploaded resume."));
        }

        SkillIntelligenceProvider.ExtractionResult extraction = skillIntelligenceProvider.extractFromResume(content);
        List<String> extractedSkills = extraction.claims().stream()
                .map(SkillIntelligenceProvider.ExtractedSkillFact::skill)
                .distinct()
                .collect(Collectors.toList());
        if (extractedSkills.isEmpty()) {
            extractedSkills = aiExtractionService.extractSkills(content);
        }
        Map<String, String> skillCategories = new LinkedHashMap<>();
        for (String s : extractedSkills) {
            skillCategories.put(s, aiExtractionService.categorizeSkill(s).name());
        }

        String lowerContent = content.toLowerCase();
        boolean hasEmail = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}").matcher(content).find();
        boolean hasPhone = Pattern.compile("(\\+?\\d[\\d\\s-]{7,14}\\d)").matcher(content).find();
        boolean hasEducation = lowerContent.contains("education") || lowerContent.contains("b.e") || lowerContent.contains("b.tech") || lowerContent.contains("bachelor") || lowerContent.contains("university") || lowerContent.contains("college");
        boolean hasExperience = lowerContent.contains("experience") || lowerContent.contains("internship") || lowerContent.contains("work history") || lowerContent.contains("employment");
        boolean hasProjects = lowerContent.contains("project") || lowerContent.contains("github");
        boolean hasSkillsSection = lowerContent.contains("skill") || lowerContent.contains("technolog") || !extractedSkills.isEmpty();

        SkillDtos.ResumeQualityChecks qualityChecks = new SkillDtos.ResumeQualityChecks(
                hasEmail, hasPhone, hasEducation, hasExperience, hasProjects, hasSkillsSection
        );

        int wordCount = content.trim().split("\\s+").length;
        String preview = content.trim().length() > 600 ? content.trim().substring(0, 600) + "..." : content.trim();

        // Compare against job description if provided (unified provider; preserve honest empty result from fine-tuned model)
        List<String> requiredSkills = Collections.emptyList();
        if (jobDescription != null && !jobDescription.isBlank()) {
            SkillIntelligenceProvider.RoleRequirements parsedJd = skillIntelligenceProvider.parseRole(jobDescription);
            if (parsedJd != null && parsedJd.required() != null) {
                requiredSkills = parsedJd.required().stream().filter(s -> s != null && !s.isBlank()).distinct().toList();
            } else {
                requiredSkills = aiExtractionService.extractSkills(jobDescription);
            }
        }

        Set<String> resumeSet = extractedSkills.stream().map(String::toLowerCase).collect(Collectors.toSet());
        List<String> matched = requiredSkills.stream()
                .filter(s -> resumeSet.contains(s.toLowerCase()))
                .collect(Collectors.toList());
        List<String> missing = requiredSkills.stream()
                .filter(s -> !resumeSet.contains(s.toLowerCase()))
                .collect(Collectors.toList());

        boolean hasJobDescriptionText = jobDescription != null && !jobDescription.isBlank();

        double matchPct = requiredSkills.isEmpty()
                ? 0.0
                : Math.round((matched.size() * 100.0 / requiredSkills.size()) * 10.0) / 10.0;

        String level = requiredSkills.isEmpty()
                ? (hasJobDescriptionText ? "NO_JD_SKILLS_DETECTED" : "NO_JD_PROVIDED")
                : (matchPct >= 80 ? "HIGH_MATCH" : matchPct >= 50 ? "MODERATE_MATCH" : "CRITICAL_GAP");

        String summary = requiredSkills.isEmpty()
                ? (hasJobDescriptionText
                        ? String.format("Extracted %d skills from '%s', but no specific technical or domain skills were detected in the Job Description text. Paste the full requirements/qualifications section (languages, frameworks, tools) to compute an ATS match.",
                                extractedSkills.size(), fileName)
                        : String.format("Extracted %d verified skills across %d words from '%s'. Add a target Job Description to run ATS skill-gap matching.",
                                extractedSkills.size(), wordCount, fileName))
                : String.format("Resume '%s' matches %.1f%% (%d/%d) of target job requirements [Model: %s]. Matched: %s. Missing: %s.",
                        fileName, matchPct, matched.size(), requiredSkills.size(),
                        extraction.modelName(),
                        matched.isEmpty() ? "none" : String.join(", ", matched),
                        missing.isEmpty() ? "none" : String.join(", ", missing));

        SkillDtos.ResumeCheckResponse response = new SkillDtos.ResumeCheckResponse(
                fileName,
                wordCount,
                preview,
                extractedSkills,
                skillCategories,
                qualityChecks,
                matchPct,
                matched,
                missing,
                level,
                summary
        );

        // Persist extracted resume record for the authenticated user unless dry-run (persist=false)
        if (persist && authentication != null && authentication.isAuthenticated() && authentication.getPrincipal() instanceof User user) {
            ResumeRecord record = resumeRecordRepository.findByUserId(user.getId()).orElseGet(ResumeRecord::new);
            record.setUserId(user.getId());
            record.setFileName(fileName);
            record.setWordCount(wordCount);
            record.setExtractedTextPreview(preview);
            record.setExtractedSkillsCsv(String.join(", ", extractedSkills));
            record.setCandidateName(user.getFullName());

            Matcher emailMatcher = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}").matcher(content);
            record.setCandidateEmail(emailMatcher.find() ? emailMatcher.group() : user.getEmail());

            Matcher phoneMatcher = Pattern.compile("(\\+?\\d[\\d\\s-]{7,14}\\d)").matcher(content);
            record.setCandidatePhone(phoneMatcher.find() ? phoneMatcher.group().trim() : "");

            record.setEducationSummary(hasEducation ? extractSectionSnippet(content, "education") : "");
            record.setExperienceSummary(hasExperience ? extractSectionSnippet(content, "experience") : "");
            record.setProjectsSummary(hasProjects ? extractSectionSnippet(content, "project") : "");
            record.setCertificationsSummary(lowerContent.contains("certif") ? extractSectionSnippet(content, "certif") : "");

            int passedChecks = (hasEmail ? 1 : 0) + (hasPhone ? 1 : 0) + (hasEducation ? 1 : 0)
                    + (hasExperience ? 1 : 0) + (hasProjects ? 1 : 0) + (hasSkillsSection ? 1 : 0);
            record.setQualityScore((int) Math.round((passedChecks * 100.0) / 6.0));
            record.setUpdatedAt(LocalDateTime.now());
            resumeRecordRepository.save(record);

            try {
                Trainee employee = claimService.resolveEmployeeForUser(user);
                claimService.syncResumeExtractedClaims(employee, extractedSkills, extraction.modelName(), extraction.promptVersion());
            } catch (Exception ignored) {
                // If user has no Trainee/EmployeeProfile record, skip claim sync
            }
        }

        return ResponseEntity.ok(ApiResponse.ok("Resume analyzed successfully", response));
    }

    @GetMapping("/my-resume")
    @Operation(summary = "Get the currently logged-in user's saved resume record (null if none uploaded yet)")
    public ResponseEntity<ApiResponse<ResumeRecord>> getMyResume(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            return ResponseEntity.status(401).body(ApiResponse.error("Authentication required"));
        }
        ResumeRecord record = resumeRecordRepository.findByUserId(user.getId()).orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(record));
    }

    public record UpdateMyResumeRequest(
            String candidateName,
            String candidateEmail,
            String candidatePhone,
            String extractedSkillsCsv,
            String educationSummary,
            String experienceSummary,
            String projectsSummary,
            String certificationsSummary
    ) {}

    @PutMapping("/my-resume")
    @Operation(summary = "Review and update extracted resume details for the logged-in user")
    public ResponseEntity<ApiResponse<ResumeRecord>> updateMyResume(
            @RequestBody UpdateMyResumeRequest updates,
            Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            return ResponseEntity.status(401).body(ApiResponse.error("Authentication required"));
        }
        ResumeRecord record = resumeRecordRepository.findByUserId(user.getId()).orElseGet(ResumeRecord::new);
        record.setUserId(user.getId());
        if (updates != null) {
            if (updates.candidateName() != null) record.setCandidateName(updates.candidateName());
            if (updates.candidateEmail() != null) record.setCandidateEmail(updates.candidateEmail());
            if (updates.candidatePhone() != null) record.setCandidatePhone(updates.candidatePhone());
            if (updates.extractedSkillsCsv() != null) record.setExtractedSkillsCsv(updates.extractedSkillsCsv());
            if (updates.educationSummary() != null) record.setEducationSummary(updates.educationSummary());
            if (updates.experienceSummary() != null) record.setExperienceSummary(updates.experienceSummary());
            if (updates.projectsSummary() != null) record.setProjectsSummary(updates.projectsSummary());
            if (updates.certificationsSummary() != null) record.setCertificationsSummary(updates.certificationsSummary());
        }

        boolean hasEmail = record.getCandidateEmail() != null && !record.getCandidateEmail().isBlank();
        boolean hasPhone = record.getCandidatePhone() != null && !record.getCandidatePhone().isBlank();
        boolean hasEdu = record.getEducationSummary() != null && !record.getEducationSummary().isBlank();
        boolean hasExp = record.getExperienceSummary() != null && !record.getExperienceSummary().isBlank();
        boolean hasProj = record.getProjectsSummary() != null && !record.getProjectsSummary().isBlank();
        boolean hasSkills = record.getExtractedSkillsCsv() != null && !record.getExtractedSkillsCsv().isBlank();
        int passed = (hasEmail ? 1 : 0) + (hasPhone ? 1 : 0) + (hasEdu ? 1 : 0)
                + (hasExp ? 1 : 0) + (hasProj ? 1 : 0) + (hasSkills ? 1 : 0);
        record.setQualityScore((int) Math.round((passed * 100.0) / 6.0));
        record.setUpdatedAt(LocalDateTime.now());

        ResumeRecord saved = resumeRecordRepository.save(record);
        if (updates != null && updates.extractedSkillsCsv() != null) {
            List<String> editedSkills = Arrays.stream(updates.extractedSkillsCsv().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList();
            try {
                Trainee employee = claimService.resolveEmployeeForUser(user);
                claimService.syncResumeExtractedClaims(employee, editedSkills, "user-edited-resume", "1.0");
            } catch (Exception ignored) {
                // Users without a Trainee profile skip claim sync
            }
        }
        return ResponseEntity.ok(ApiResponse.ok("Resume profile updated", saved));
    }

    public record DocumentTextResponse(String fileName, String text, int wordCount, List<String> extractedSkills) {}

    @PostMapping(value = "/extract-document-text", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Extract plain text, word count, and skills from an uploaded Job Description (.pdf, .docx, .txt, .md)")
    public ResponseEntity<ApiResponse<DocumentTextResponse>> extractDocumentText(
            @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Please upload a job description file (.pdf, .docx, .txt, .md)."));
        }
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "job-description.txt";
        String lowerName = fileName.toLowerCase();
        String content;
        try {
            if (lowerName.endsWith(".pdf")) {
                try (PDDocument document = Loader.loadPDF(file.getBytes())) {
                    content = new PDFTextStripper().getText(document);
                }
            } else if (lowerName.endsWith(".docx")) {
                content = extractTextFromDocx(file.getBytes());
            } else {
                content = new String(file.getBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Could not parse job description file: " + e.getMessage()));
        }
        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("No readable text found in the uploaded file."));
        }
        String trimmed = content.trim();
        int wordCount = trimmed.split("\\s+").length;
        SkillIntelligenceProvider.RoleRequirements parsedJd = skillIntelligenceProvider.parseRole(trimmed);
        List<String> extracted = (parsedJd != null && parsedJd.required() != null && !parsedJd.required().isEmpty())
                ? parsedJd.required().stream().filter(s -> s != null && !s.isBlank()).distinct().toList()
                : aiExtractionService.extractSkills(trimmed);
        return ResponseEntity.ok(ApiResponse.ok("Job description parsed successfully",
                new DocumentTextResponse(fileName, trimmed, wordCount, extracted)));
    }

    public record ParsedJdResponse(String fileName, String text, List<String> extractedSkills, String summary) {}

    @PostMapping(value = "/parse-jd", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload and parse a Job Description file (.pdf, .docx, .txt, .md) locally with zero external API calls")
    public ResponseEntity<ApiResponse<ParsedJdResponse>> parseJobDescriptionFile(
            @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Please upload a job description file (.pdf, .docx, .txt, .md)."));
        }
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "job-description.txt";
        String lowerName = fileName.toLowerCase();
        String content;
        try {
            if (lowerName.endsWith(".pdf")) {
                try (PDDocument document = Loader.loadPDF(file.getBytes())) {
                    content = new PDFTextStripper().getText(document);
                }
            } else if (lowerName.endsWith(".docx")) {
                content = extractTextFromDocx(file.getBytes());
            } else {
                content = new String(file.getBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Could not parse job description file: " + e.getMessage()));
        }
        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("No readable text found in the uploaded job description."));
        }
        String trimmed = content.trim();
        SkillIntelligenceProvider.ExtractionResult res = skillIntelligenceProvider.extractFromResume(trimmed);
        List<String> extracted = res.claims().stream().map(SkillIntelligenceProvider.ExtractedSkillFact::skill).distinct().toList();
        if (extracted.isEmpty()) {
            extracted = aiExtractionService.extractSkills(trimmed);
        }
        String summary = String.format("Parsed '%s' locally (%d required skills identified).", fileName, extracted.size());
        return ResponseEntity.ok(ApiResponse.ok("Job description parsed", new ParsedJdResponse(fileName, trimmed, extracted, summary)));
    }



    public record LiveJobSearchRequest(String company, String role, String jobUrl) {}

    @PostMapping("/search-live-jobs")
    @Operation(summary = "Search verified public ATS career feeds (Greenhouse, Ashby, Lever, Workable), SkillLoop DB, or fetch a direct job URL")
    public ResponseEntity<ApiResponse<LiveJobListingService.LiveJobSearchResponse>> searchLiveJobs(
            @RequestBody LiveJobSearchRequest request) {
        if (request == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Provide a company name or direct job URL."));
        }
        LiveJobListingService.LiveJobSearchResponse resp =
                liveJobListingService.searchLiveJobs(request.company(), request.role(), request.jobUrl());
        return ResponseEntity.ok(ApiResponse.ok(resp.message(), resp));
    }

    private String extractSectionSnippet(String content, String keyword) {
        String lower = content.toLowerCase();
        int idx = lower.indexOf(keyword);
        if (idx < 0) return "";
        int end = Math.min(content.length(), idx + 220);
        return content.substring(idx, end).replaceAll("\\s+", " ").trim();
    }

    private static final int MAX_DOCX_ENTRIES = 256;
    private static final int MAX_DOCX_XML_BYTES = 5 * 1024 * 1024; // 5 MB uncompressed ceiling

    private String extractTextFromDocx(byte[] bytes) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            int entriesSeen = 0;
            while ((entry = zis.getNextEntry()) != null) {
                if (++entriesSeen > MAX_DOCX_ENTRIES) {
                    throw new IllegalArgumentException("DOCX archive exceeds maximum allowed entry count");
                }
                if ("word/document.xml".equals(entry.getName())) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];
                    int totalRead = 0;
                    int len;
                    while ((len = zis.read(buffer)) != -1) {
                        totalRead += len;
                        if (totalRead > MAX_DOCX_XML_BYTES) {
                            throw new IllegalArgumentException("DOCX document.xml exceeds maximum uncompressed size limit (5 MB)");
                        }
                        out.write(buffer, 0, len);
                    }
                    String xml = out.toString(StandardCharsets.UTF_8);
                    String text = xml.replaceAll("</w:p>", "\n")
                            .replaceAll("<[^>]+>", " ")
                            .replaceAll("&amp;", "&")
                            .replaceAll("&lt;", "<")
                            .replaceAll("&gt;", ">")
                            .replaceAll("[ \\t]+", " ");
                    sb.append(text);
                    break;
                }
            }
        }
        return sb.toString().trim();
    }
}

