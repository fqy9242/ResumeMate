package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.ResumeModels.HistoryRecord;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.SkillCommand;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;
import top.codeflux.resumeMate.domain.ResumeModels.TemplateOption;
import top.codeflux.resumeMate.service.PdfExportService;
import top.codeflux.resumeMate.service.ResumeDataService;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ResumeResourceController {

    private final ResumeDataService resumeDataService;
    private final PdfExportService pdfExportService;

    public ResumeResourceController(ResumeDataService resumeDataService, PdfExportService pdfExportService) {
        this.resumeDataService = resumeDataService;
        this.pdfExportService = pdfExportService;
    }

    @GetMapping("/projects")
    public ApiResponse<List<ProjectExperience>> getProjects() {
        return ApiResponse.ok(resumeDataService.getProjects());
    }

    @PostMapping("/projects")
    public ApiResponse<ProjectExperience> saveProject(@RequestBody ProjectExperience request) {
        return ApiResponse.ok(resumeDataService.saveProject(request));
    }

    @PostMapping("/projects/{id}/optimize")
    public ApiResponse<ProjectExperience> optimizeProject(@PathVariable String id) {
        return ApiResponse.ok(resumeDataService.optimizeProject(id));
    }

    @DeleteMapping("/projects/{id}")
    public ApiResponse<Void> deleteProject(@PathVariable String id) {
        resumeDataService.deleteProject(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/skills")
    public ApiResponse<List<SkillGroup>> getSkills() {
        return ApiResponse.ok(resumeDataService.getSkillGroups());
    }

    @PostMapping("/skills")
    public ApiResponse<List<SkillGroup>> saveSkill(@RequestBody SkillCommand request) {
        return ApiResponse.ok(resumeDataService.saveSkill(request));
    }

    @PostMapping("/skills/extract")
    public ApiResponse<List<SkillItem>> extractSkills(@RequestBody SkillCommand request) {
        return ApiResponse.ok(resumeDataService.extractSkills(request.targetRole()));
    }

    @GetMapping("/resumes/templates")
    public ApiResponse<List<TemplateOption>> getTemplates() {
        return ApiResponse.ok(resumeDataService.getTemplates());
    }

    @GetMapping("/resumes/generated")
    public ApiResponse<ResumeDocumentData> getGeneratedResume() {
        return ApiResponse.ok(resumeDataService.getGeneratedResume());
    }

    @GetMapping("/resumes/preview")
    public ApiResponse<ResumeDocumentData> getPreviewResume() {
        return ApiResponse.ok(resumeDataService.getPreviewResume());
    }

    @GetMapping("/history")
    public ApiResponse<List<HistoryRecord>> getHistoryRecords() {
        return ApiResponse.ok(resumeDataService.getHistoryRecords());
    }

    @PostMapping("/history")
    public ApiResponse<HistoryRecord> saveHistoryRecord(@RequestBody HistoryRecord request) {
        return ApiResponse.ok(resumeDataService.saveHistoryRecord(request));
    }

    @DeleteMapping("/history/{id}")
    public ApiResponse<Void> deleteHistoryRecord(@PathVariable String id) {
        resumeDataService.deleteHistoryRecord(id);
        return ApiResponse.ok(null);
    }

    @PostMapping(value = "/resumes/export/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> exportResumePdf(@RequestBody ResumeDocumentData resume) {
        String filename = (resume.name() == null || resume.name().isBlank() ? "resume" : resume.name()) + ".pdf";
        byte[] pdf = pdfExportService.exportResume(resume);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(pdf);
    }
}
