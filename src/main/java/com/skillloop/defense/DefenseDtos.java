package com.skillloop.defense;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.time.LocalDateTime;
import java.util.List;

public class DefenseDtos {

    public static class StartDefenseRequest {
        private Long skillClaimId;
        @NotBlank(message = "Skill name is required")
        private String skillName;
        @NotBlank(message = "Work title is required")
        private String workTitle;
        @NotBlank(message = "Code snippet, PR diff, or architecture note is required")
        private String artifactSnippet;
        private String artifactUrl;
        private boolean aiAssistedDisclosure = true;

        public Long getSkillClaimId() { return skillClaimId; }
        public void setSkillClaimId(Long skillClaimId) { this.skillClaimId = skillClaimId; }
        public String getSkillName() { return skillName; }
        public void setSkillName(String skillName) { this.skillName = skillName; }
        public String getWorkTitle() { return workTitle; }
        public void setWorkTitle(String workTitle) { this.workTitle = workTitle; }
        public String getArtifactSnippet() { return artifactSnippet; }
        public void setArtifactSnippet(String artifactSnippet) { this.artifactSnippet = artifactSnippet; }
        public String getArtifactUrl() { return artifactUrl; }
        public void setArtifactUrl(String artifactUrl) { this.artifactUrl = artifactUrl; }
        public boolean isAiAssistedDisclosure() { return aiAssistedDisclosure; }
        public void setAiAssistedDisclosure(boolean aiAssistedDisclosure) { this.aiAssistedDisclosure = aiAssistedDisclosure; }
    }

    public static class AnswerItem {
        @NotBlank(message = "Question ID is required")
        private String questionId;
        @NotBlank(message = "Defense answer is required")
        private String answer;

        public AnswerItem() {}
        public AnswerItem(String questionId, String answer) {
            this.questionId = questionId;
            this.answer = answer;
        }
        public String getQuestionId() { return questionId; }
        public void setQuestionId(String questionId) { this.questionId = questionId; }
        public String getAnswer() { return answer; }
        public void setAnswer(String answer) { this.answer = answer; }
    }

    public static class SubmitAnswersRequest {
        @NotEmpty(message = "Answers for defense questions are required")
        private List<AnswerItem> answers;

        public List<AnswerItem> getAnswers() { return answers; }
        public void setAnswers(List<AnswerItem> answers) { this.answers = answers; }
    }

    public record DefenseQuestion(
            String id,
            String category,
            String injectedFault,
            String prompt,
            List<String> expectedSignals
    ) {}

    public record QuestionFeedback(
            String questionId,
            int score,
            boolean passed,
            String feedback
    ) {}

    public record DefenseSessionView(
            Long id,
            Long skillClaimId,
            String skillName,
            String workTitle,
            String artifactSnippet,
            String artifactUrl,
            boolean aiAssistedDisclosure,
            DefenseSession.DefenseStatus status,
            List<DefenseQuestion> questions,
            List<AnswerItem> answers,
            List<QuestionFeedback> questionFeedback,
            Integer comprehensionScore,
            String socraticFeedback,
            String evaluatorProvider,
            Long promotedEvidenceId,
            boolean employerVisible,
            LocalDateTime createdAt,
            LocalDateTime evaluatedAt,
            LocalDateTime promotedAt
    ) {}
}