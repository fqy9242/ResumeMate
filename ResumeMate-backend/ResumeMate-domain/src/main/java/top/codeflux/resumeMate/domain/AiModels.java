package top.codeflux.resumeMate.domain;

import java.util.List;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;

public final class AiModels {

    private AiModels() {
    }

    public record JdAnalysisRequest(String rawDescription, String title, String company) {
    }

    public record GenerateResumeRequest(String templateTitle, String targetRole) {
    }

    public record MatchAnalysisRequest(String targetRole, String jdText, String resumeDocumentId) {
    }

    public record OptimizationRequest(String targetRole) {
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
            String optimized
    ) {
    }
}
