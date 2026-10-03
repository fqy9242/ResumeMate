package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.AiModels.GenerateResumeRequest;
import top.codeflux.resumeMate.domain.AiModels.HelpAssistantAnswer;
import top.codeflux.resumeMate.domain.AiModels.HelpAssistantRequest;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysis;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysisRequest;
import top.codeflux.resumeMate.domain.AiModels.MatchAnalysisRequest;
import top.codeflux.resumeMate.domain.AiModels.MatchReport;
import top.codeflux.resumeMate.domain.AiModels.OptimizationRequest;
import top.codeflux.resumeMate.domain.AiModels.OptimizeSuggestion;
import top.codeflux.resumeMate.domain.AiModels.ProfileDiagnosis;
import top.codeflux.resumeMate.domain.AiModels.ProfileDiagnosisRequest;
import top.codeflux.resumeMate.domain.AiModels.ProfileIntroduction;
import top.codeflux.resumeMate.domain.AiModels.ProfileIntroductionRequest;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationGuidance;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationGuidanceRequest;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationTask;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJobResult;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.service.ResumeAiService;
import top.codeflux.resumeMate.service.ResumeGenerationService;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ResumeAiController {

    private final ResumeAiService resumeAiService;
    private final ResumeGenerationService resumeGenerationService;

    public ResumeAiController(
            ResumeAiService resumeAiService,
            ResumeGenerationService resumeGenerationService
    ) {
        this.resumeAiService = resumeAiService;
        this.resumeGenerationService = resumeGenerationService;
    }

    @GetMapping("/jd/sample")
    public ApiResponse<JdAnalysis> getSampleJdAnalysis() {
        return ApiResponse.ok(resumeAiService.getSampleJdAnalysis());
    }

    @PostMapping("/jd/analyze")
    public ApiResponse<JdAnalysis> analyzeJd(@RequestBody JdAnalysisRequest request) {
        return ApiResponse.ok(resumeAiService.analyzeJd(request));
    }

    @GetMapping("/match/report")
    public ApiResponse<MatchReport> getMatchReport() {
        return ApiResponse.ok(resumeAiService.getMatchReport());
    }

    @PostMapping("/match/analyze")
    public ApiResponse<MatchReport> analyzeMatch(@RequestBody MatchAnalysisRequest request) {
        return ApiResponse.ok(resumeAiService.analyzeMatch(request));
    }

    @GetMapping("/optimize/suggestions")
    public ApiResponse<List<OptimizeSuggestion>> getOptimizeSuggestions() {
        return ApiResponse.ok(resumeAiService.getOptimizeSuggestions());
    }

    @PostMapping("/optimize")
    public ApiResponse<List<OptimizeSuggestion>> optimizeResume(@RequestBody OptimizationRequest request) {
        return ApiResponse.ok(resumeAiService.optimizeResume(request));
    }

    @PostMapping("/profile/diagnose")
    public ApiResponse<ProfileDiagnosis> diagnoseProfile(@RequestBody ProfileDiagnosisRequest request) {
        return ApiResponse.ok(resumeAiService.diagnoseProfile(request));
    }

    @PostMapping("/profile/introduction")
    public ApiResponse<ProfileIntroduction> writeProfileIntroduction(@RequestBody ProfileIntroductionRequest request) {
        return ApiResponse.ok(resumeAiService.writeProfileIntroduction(request));
    }

    @PostMapping("/help/assistant")
    public ApiResponse<HelpAssistantAnswer> answerHelpQuestion(@RequestBody HelpAssistantRequest request) {
        return ApiResponse.ok(resumeAiService.answerHelpQuestion(request));
    }

    @PostMapping("/resumes/generate")
    public ApiResponse<ResumeGenerationTask> generateResume(@RequestBody GenerateResumeRequest request) {
        return ApiResponse.ok(resumeGenerationService.submit(request));
    }

    @GetMapping("/resumes/generation-tasks/{id}")
    public ApiResponse<ResumeGenerationTask> getResumeGenerationTask(@PathVariable String id) {
        return ApiResponse.ok(resumeGenerationService.get(id));
    }

    @GetMapping("/resumes/generation-tasks")
    public ApiResponse<List<ResumeGenerationTask>> getResumeGenerationTasks() {
        return ApiResponse.ok(resumeGenerationService.listRecent());
    }

    @PostMapping("/resumes/generation-guidance")
    public ApiResponse<ResumeGenerationGuidance> guideResumeGeneration(@RequestBody ResumeGenerationGuidanceRequest request) {
        return ApiResponse.ok(resumeAiService.guideResumeGeneration(request));
    }

    @PostMapping("/resume-documents/{id}/review")
    public ApiResponse<ResumeReview> reviewResume(@PathVariable String id) {
        return ApiResponse.ok(resumeAiService.reviewResume(id));
    }

    @GetMapping("/resume-documents/{id}/related-jobs")
    public ApiResponse<RelatedJobResult> findRelatedJobs(
            @PathVariable String id,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        return ApiResponse.ok(resumeAiService.findRelatedJobs(id, page, size));
    }
}
