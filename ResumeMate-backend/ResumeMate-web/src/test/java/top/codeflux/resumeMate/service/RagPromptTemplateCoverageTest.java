package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RagPromptTemplateCoverageTest {

    private final PromptTemplateService promptTemplateService = new PromptTemplateService();

    @Test
    void everyResumeIntelligencePromptAcceptsRetrievedKnowledge() {
        List<String> ragPrompts = List.of(
                "help-assistant-user.txt",
                "jd-analysis-user.txt",
                "job-keyword-recommendation-user.txt",
                "match-analysis-user.txt",
                "profile-diagnosis-user.txt",
                "profile-introduction-user.txt",
                "project-optimization-user.txt",
                "resume-generation-enhancement-user.txt",
                "resume-generation-guidance-user.txt",
                "resume-optimization-user.txt",
                "resume-review-user.txt",
                "skill-extraction-user.txt"
        );

        assertThat(ragPrompts)
                .allSatisfy(filename -> assertThat(promptTemplateService.load(filename))
                        .as("RAG placeholder in %s", filename)
                        .contains("{{ragContext}}"));
    }
}
