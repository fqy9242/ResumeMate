package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletRequest;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.HistoryRecord;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeContactAccess;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeShare;
import top.codeflux.resumeMate.domain.ResumeModels.SkillCommand;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;
import top.codeflux.resumeMate.domain.ResumeModels.TemplateOption;
import top.codeflux.resumeMate.domain.ResumeModels.WorkItem;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.service.PdfExportService;
import top.codeflux.resumeMate.service.ResumeAiService;
import top.codeflux.resumeMate.service.ResumeDataService;
import top.codeflux.resumeMate.service.ResumeReviewDispatcher;

import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.List;
import java.time.Duration;

@RestController
@RequestMapping("/api")
public class ResumeResourceController {

    private final ResumeDataService resumeDataService;
    private final ResumeAiService resumeAiService;
    private final PdfExportService pdfExportService;
    private final ResumeReviewDispatcher resumeReviewDispatcher;
    private final String configuredPublicBaseUrl;

    public ResumeResourceController(
            ResumeDataService resumeDataService,
            PdfExportService pdfExportService,
            ResumeAiService resumeAiService,
            ResumeReviewDispatcher resumeReviewDispatcher,
            @Value("${resumemate.share.public-base-url:}") String configuredPublicBaseUrl
    ) {
        this.resumeDataService = resumeDataService;
        this.pdfExportService = pdfExportService;
        this.resumeAiService = resumeAiService;
        this.resumeReviewDispatcher = resumeReviewDispatcher;
        this.configuredPublicBaseUrl = configuredPublicBaseUrl == null ? "" : configuredPublicBaseUrl.trim();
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
        return ApiResponse.ok(resumeAiService.optimizeProject(id));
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
        return ApiResponse.ok(resumeAiService.extractSkills(request == null ? "" : request.targetRole()));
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

    @GetMapping("/resume-documents")
    public ApiResponse<List<ResumeArchive>> getResumeArchives() {
        return ApiResponse.ok(resumeDataService.getResumeArchives());
    }

    @PostMapping("/resume-documents")
    public ApiResponse<ResumeArchive> createResumeArchive(@RequestBody ResumeArchive request) {
        return ApiResponse.ok(resumeDataService.archiveGeneratedResume(
                request == null ? null : request.resume(),
                request == null ? "" : request.templateTitle(),
                request == null ? "" : request.position(),
                request == null ? "" : request.name()
        ));
    }

    @PostMapping(value = "/resume-documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ResumeArchive> uploadResumeArchive(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "position", required = false) String position
    ) throws java.io.IOException {
        ResumeArchive saved = resumeDataService.uploadResumeArchive(
                file.getBytes(),
                file.getOriginalFilename(),
                file.getContentType(),
                name,
                position
        );
        resumeReviewDispatcher.dispatch(saved.id(), CurrentUserContext.requiredUserId());
        return ApiResponse.ok(saved);
    }

    @GetMapping("/resume-documents/{id}")
    public ApiResponse<ResumeArchive> getResumeArchive(@PathVariable String id) {
        return ApiResponse.ok(resumeDataService.getResumeArchive(id));
    }

    @GetMapping("/public/resume-documents/{id}")
    public ApiResponse<ResumeArchive> getPublicResumeArchive(@PathVariable String id) {
        return ApiResponse.ok(resumeDataService.getPublicResumeArchive(id));
    }

    @GetMapping("/public/resume-documents/{id}/text")
    public ApiResponse<String> getPublicResumeArchiveText(@PathVariable String id) {
        return ApiResponse.ok(resumeDataService.getPublicResumeArchiveRawText(id));
    }

    @GetMapping("/public/users/{userId}/avatar")
    public ResponseEntity<byte[]> getPublicUserAvatar(@PathVariable String userId) {
        try {
            ResumeDataService.PublicImage image = resumeDataService.readPublicAvatar(userId);
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.maxAge(Duration.ofMinutes(1)).cachePublic())
                    .header("X-Content-Type-Options", "nosniff")
                    .contentType(MediaType.parseMediaType(image.contentType()))
                    .body(image.content());
        } catch (RuntimeException error) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/public/resume-documents/{id}/contact-access")
    public ApiResponse<ResumeContactAccess> getPublicResumeContactAccess(@PathVariable String id) {
        return ApiResponse.ok(resumeDataService.getPublicResumeContactAccess(id));
    }

    @GetMapping("/resume-documents/{id}/text")
    public ApiResponse<String> getResumeArchiveText(@PathVariable String id) {
        return ApiResponse.ok(resumeDataService.getResumeArchiveRawText(id));
    }

    @GetMapping(value = "/public/resume-documents/{id}/thumbnail", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getPublicResumeArchiveThumbnail(@PathVariable String id) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(resumeDataService.readPublicResumeArchiveThumbnail(id));
    }

    @PutMapping("/resume-documents/{id}")
    public ApiResponse<ResumeArchive> updateResumeArchive(@PathVariable String id, @RequestBody ResumeArchive request) {
        return ApiResponse.ok(resumeDataService.updateResumeArchive(id, request));
    }

    @PostMapping("/resume-documents/{id}/share")
    public ApiResponse<ResumeShare> shareResumeArchive(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(resumeDataService.shareResumeArchive(id, publicBaseUrl(request)));
    }

    @PostMapping("/resume-documents/{id}/contact-access/request")
    public ApiResponse<ResumeContactAccess> requestResumeContactAccess(@PathVariable String id) {
        return ApiResponse.ok(resumeDataService.requestResumeContactAccess(id));
    }

    @PostMapping("/resume-documents/{id}/contact-access/approve")
    public ApiResponse<ResumeContactAccess> approveResumeContactAccess(
            @PathVariable String id,
            @RequestBody ContactAccessApprovalRequest request
    ) {
        String notificationId = request == null ? "" : request.notificationId();
        return ApiResponse.ok(resumeDataService.approveResumeContactAccess(id, notificationId));
    }

    @DeleteMapping("/resume-documents/{id}")
    public ApiResponse<Void> deleteResumeArchive(@PathVariable String id) {
        resumeDataService.deleteResumeArchive(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/resume-documents/{id}/download")
    public ResponseEntity<byte[]> downloadResumeArchive(
            @PathVariable String id,
            @RequestParam(value = "inline", defaultValue = "false") boolean inline
    ) {
        ResumeArchive archive = resumeDataService.getResumeArchive(id);
        byte[] pdf = resumeDataService.readResumeArchivePdf(id);
        return fileResponse(archive, pdf, inline);
    }

    @GetMapping("/public/resume-documents/{id}/download")
    public ResponseEntity<byte[]> downloadPublicResumeArchive(
            @PathVariable String id,
            @RequestParam(value = "inline", defaultValue = "false") boolean inline
    ) {
        if (!resumeDataService.isPublicPdfArchive(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        ResumeArchive archive = resumeDataService.getPublicResumeArchive(id);
        byte[] file = resumeDataService.readPublicResumeArchiveFile(id);
        return pdfFileResponse(archive, file, inline);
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
    public ResponseEntity<byte[]> exportResumePdf(@RequestBody ResumeExportRequest request) {
        ResumeDocumentData resume = request.resolveResume();
        String templateTitle = request.templateTitle();
        String filename = (resume.name() == null || resume.name().isBlank() ? "resume" : resume.name()) + ".pdf";
        byte[] pdf = pdfExportService.exportResume(resume, templateTitle);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8)
                        .build()
                .toString())
                .body(pdf);
    }

    public record ResumeExportRequest(
            String templateTitle,
            ResumeDocumentData resume,
            String name,
            String title,
            List<String> contacts,
            String summary,
            List<String> skills,
            List<ProjectItem> projects,
            List<WorkItem> work,
            Education education,
            List<Education> educations,
            String photoUrl,
            String photoStorageKey
    ) {
        private ResumeDocumentData resolveResume() {
            if (resume != null) {
                return resume;
            }
            return new ResumeDocumentData(name, title, contacts, summary, skills, projects, work, education, educations, photoUrl, photoStorageKey);
        }
    }

    public record ContactAccessApprovalRequest(String notificationId) {
    }

    private String publicBaseUrl(HttpServletRequest request) {
        if (!configuredPublicBaseUrl.isBlank()) {
            return configuredPublicBaseUrl;
        }
        String origin = request.getHeader("Origin");
        if (isAllowedOrigin(origin, request)) {
            return origin;
        }
        String forwardedProto = request.getHeader("X-Forwarded-Proto");
        String forwardedHost = request.getHeader("X-Forwarded-Host");
        if (forwardedProto != null && !forwardedProto.isBlank() && forwardedHost != null && !forwardedHost.isBlank()) {
            return forwardedProto + "://" + forwardedHost;
        }
        return request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();
    }

    private boolean isAllowedOrigin(String origin, HttpServletRequest request) {
        if (origin == null || origin.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(origin.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                return false;
            }
            if (host == null || host.isBlank()) {
                return false;
            }
            String serverName = request.getServerName();
            return host.equalsIgnoreCase(serverName)
                    || "localhost".equalsIgnoreCase(host)
                    || "127.0.0.1".equals(host)
                    || "::1".equals(host);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private String downloadContentType(ResumeArchive archive) {
        if (archive.contentType() != null && !archive.contentType().isBlank()) {
            return archive.contentType();
        }
        String filename = archive.fileName() == null ? "" : archive.fileName().toLowerCase();
        if (filename.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        if (filename.endsWith(".txt")) {
            return MediaType.TEXT_PLAIN_VALUE;
        }
        if (filename.endsWith(".md")) {
            return "text/markdown";
        }
        return MediaType.APPLICATION_PDF_VALUE;
    }

    private ResponseEntity<byte[]> fileResponse(ResumeArchive archive, byte[] content, boolean inline) {
        ContentDisposition.Builder disposition = inline ? ContentDisposition.inline() : ContentDisposition.attachment();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(downloadContentType(archive)))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition
                        .filename(archive.fileName(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(content);
    }

    private ResponseEntity<byte[]> pdfFileResponse(ResumeArchive archive, byte[] content, boolean inline) {
        ContentDisposition.Builder disposition = inline ? ContentDisposition.inline() : ContentDisposition.attachment();
        String fileName = archive.fileName() == null || archive.fileName().toLowerCase().endsWith(".pdf")
                ? archive.fileName()
                : (archive.fileName() + ".pdf");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition
                        .filename(fileName == null || fileName.isBlank() ? "resume.pdf" : fileName, StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(content);
    }
}
