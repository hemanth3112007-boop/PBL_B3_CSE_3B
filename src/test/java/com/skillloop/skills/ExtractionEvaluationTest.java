package com.skillloop.skills;

import org.junit.jupiter.api.Test;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ExtractionEvaluationTest {

    private record SampleResume(String text, Set<String> expectedSkills) {}

    @Test
    void heuristicExtractionMeetsPrecisionAndRecallThresholdAcrossTwentyResumes() {
        HeuristicSkillIntelligenceProvider provider = new HeuristicSkillIntelligenceProvider(new AiSkillExtractionService());

        List<SampleResume> dataset = List.of(
                new SampleResume("Experienced in Java, Spring Boot, SQL, and Docker.", Set.of("Java", "Spring Boot", "SQL", "Docker")),
                new SampleResume("Built Python and Pandas pipelines with PostgreSQL and AWS.", Set.of("Python", "Pandas", "PostgreSQL", "AWS")),
                new SampleResume("Frontend engineer using React, TypeScript, and Git.", Set.of("React", "TypeScript", "Git")),
                new SampleResume("Data Analyst skilled in Excel, Power BI, and SQL.", Set.of("Excel", "Power BI", "SQL")),
                new SampleResume("Cloud engineer managing Kubernetes, Docker, Linux, and AWS.", Set.of("Kubernetes", "Docker", "Linux", "AWS")),
                new SampleResume("Backend developer with Node.js, MongoDB, and REST APIs.", Set.of("Node.js", "MongoDB")),
                new SampleResume("ML engineer working with Python, TensorFlow, and Scikit-learn.", Set.of("Python", "TensorFlow", "Scikit-learn")),
                new SampleResume("Full stack developer: Java, React, MySQL, and Git.", Set.of("Java", "React", "MySQL", "Git")),
                new SampleResume("DevOps specialist in Terraform, Jenkins, Docker, and Linux.", Set.of("Terraform", "Jenkins", "Docker", "Linux")),
                new SampleResume("Systems programmer with C++, Python, and Linux.", Set.of("C++", "Python", "Linux")),
                new SampleResume("BI Developer using Tableau, SQL, and Excel.", Set.of("Tableau", "SQL", "Excel")),
                new SampleResume("QA Engineer automating tests with Selenium, Java, and Git.", Set.of("Selenium", "Java", "Git")),
                new SampleResume("Web developer experienced in HTML, CSS, JavaScript, and React.", Set.of("HTML", "CSS", "JavaScript", "React")),
                new SampleResume("Database administrator managing PostgreSQL, MySQL, and SQL.", Set.of("PostgreSQL", "MySQL", "SQL")),
                new SampleResume("Microservices engineer with Spring Boot, Kafka, and Docker.", Set.of("Spring Boot", "Kafka", "Docker")),
                new SampleResume("Data Scientist proficient in Python, Statistics, and SQL.", Set.of("Python", "Statistics", "SQL")),
                new SampleResume("Android/Backend developer using Java, Kotlin, and REST API.", Set.of("Java", "Kotlin")),
                new SampleResume("Analytics lead with Power BI, Python, and Communication.", Set.of("Power BI", "Python", "Communication")),
                new SampleResume("Cloud architect with AWS, Azure, and Kubernetes.", Set.of("AWS", "Azure", "Kubernetes")),
                new SampleResume("Software engineer using Go, Docker, PostgreSQL, and Git.", Set.of("Go", "Docker", "PostgreSQL", "Git"))
        );

        int truePositives = 0;
        int falsePositives = 0;
        int falseNegatives = 0;

        for (SampleResume sample : dataset) {
            Set<String> predicted = new HashSet<>();
            provider.extractFromResume(sample.text()).claims().forEach(c -> predicted.add(c.skill().toLowerCase()));
            Set<String> expectedLower = new HashSet<>();
            sample.expectedSkills().forEach(s -> expectedLower.add(s.toLowerCase()));

            for (String p : predicted) {
                if (expectedLower.contains(p)) truePositives++;
                else falsePositives++;
            }
            for (String e : expectedLower) {
                if (!predicted.contains(e)) falseNegatives++;
            }
        }

        double precision = (double) truePositives / Math.max(1, truePositives + falsePositives);
        double recall = (double) truePositives / Math.max(1, truePositives + falseNegatives);

        assertTrue(precision >= 0.80, "Precision should be >= 0.80, was " + precision);
        assertTrue(recall >= 0.80, "Recall should be >= 0.80, was " + recall);
    }
}
