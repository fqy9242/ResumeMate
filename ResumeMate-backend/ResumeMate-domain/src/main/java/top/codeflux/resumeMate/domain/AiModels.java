package top.codeflux.resumeMate.domain;

import java.util.List;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;

public final class AiModels {

    private AiModels() {
    }

    public record JdAnalysisRequest(String rawDescription, String title, String company) {
    }

    public record GenerateResumeRequest(
            String templateTitle,
            String targetRole,
            List<ResumeGenerationAnswer> answers
    ) {
        public GenerateResumeRequest(String templateTitle, String targetRole) {
            this(templateTitle, targetRole, List.of());
        }
    }

    public record ResumeGenerationResult(
            ResumeDocumentData resume,
            ResumeReview review,
            String archiveId
    ) {
    }

    public record ResumeGenerationTask(
            String id,
            String status,
            String stage,
            int progress,
            String message,
            String error,
            String resumeId,
            String templateTitle,
            String targetRole,
            List<ResumeGenerationAnswer> answers,
            String createdAt,
            String updatedAt
    ) {
    }

    public record ResumeGenerationRecovery(String taskId, String userId) {
    }

    public record ResumeGenerationGuidanceRequest(
            String templateTitle,
            String targetRole,
            List<ResumeGenerationAnswer> answers,
            ResumeDocumentData currentResume,
            Boolean deepen
    ) {
        public ResumeGenerationGuidanceRequest(String templateTitle, String targetRole) {
            this(templateTitle, targetRole, List.of(), null, Boolean.FALSE);
        }

        public ResumeGenerationGuidanceRequest(String templateTitle, String targetRole, List<ResumeGenerationAnswer> answers) {
            this(templateTitle, targetRole, answers, null, Boolean.FALSE);
        }
    }

    public record ResumeGenerationAnswer(
            String questionId,
            String question,
            String answer
    ) {
    }

    public record ResumeGenerationQuestion(
            String id,
            String category,
            String question,
            String hint,
            String placeholder
    ) {
    }

    public record ResumeGenerationGuidance(
            String status,
            String source,
            String message,
            List<ResumeGenerationQuestion> questions,
            int progress
    ) {
    }

    public record MatchAnalysisRequest(String targetRole, String jdText, String resumeDocumentId) {
    }

    public record OptimizationRequest(
            String targetRole,
            String resumeDocumentId,
            ResumeDocumentData currentResume,
            String jdText
    ) {
        public OptimizationRequest(String targetRole) {
            this(targetRole, null, null, null);
        }
    }

    public record ProfileDiagnosisRequest(PersonalProfile profile) {
    }

    public record ProfileIntroductionRequest(PersonalProfile profile) {
    }

    public record HelpAssistantRequest(String question) {
    }

    public record HelpAssistantAnswer(
            String source,
            String answer,
            List<String> references,
            boolean ragEnhanced
    ) {
    }

    public record ProfileDiagnosis(
            String source,
            String headline,
            List<String> tips
    ) {
    }

    public record ProfileIntroduction(
            String source,
            String introduction
    ) {
    }

    public record JdAnalysis(
            String source,
            String summary,
            List<String> keywords,
            List<JdSkill> skills,
            List<String> experienceRequirements,
            List<String> bonus,
            List<JdHardRequirement> hardRequirements,
            List<JdTechnologyCluster> technologyClusters,
            List<String> hiddenRequirements,
            List<String> verificationQuestions
    ) {
    }

    public record JdSkill(String label, String priority, int percent) {
    }

    public record JdHardRequirement(
            String requirement,
            String type,
            String evidence,
            String confidence
    ) {
    }

    public record JdTechnologyCluster(
            String category,
            String core,
            List<String> relatedStack,
            String reasoning
    ) {
    }

    public record MatchReport(
            int totalScore,
            String percentile,
            List<MatchMetric> metrics,
            List<String> missingSkills,
            String diagnosis,
            List<AdviceStep> adviceSteps
    ) {
    }

    public record MatchMetric(String label, int value, String icon, String tone) {
    }

    public record AdviceStep(String title, String detail) {
    }

    public record OptimizeSuggestion(
            String tag,
            String icon,
            String tone,
            String desc,
            String original,
            String optimized,
            boolean autoApplicable
    ) {
        public OptimizeSuggestion(String tag, String icon, String tone, String desc, String original, String optimized) {
            this(tag, icon, tone, desc, original, optimized, true);
        }
    }
}
