package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.DashboardData;
import top.codeflux.resumeMate.domain.DashboardStat;
import top.codeflux.resumeMate.domain.QuickAction;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.EducationExperience;
import top.codeflux.resumeMate.domain.ResumeModels.HistoryRecord;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeContactAccess;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeShare;
import top.codeflux.resumeMate.domain.ResumeModels.SkillCommand;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;
import top.codeflux.resumeMate.domain.ResumeModels.TemplateOption;
import top.codeflux.resumeMate.persistence.GeneratedResumeRepository;
import top.codeflux.resumeMate.persistence.HistoryRepository;
import top.codeflux.resumeMate.persistence.ProfileRepository;
import top.codeflux.resumeMate.persistence.ProjectRepository;
import top.codeflux.resumeMate.persistence.ResumeDocumentRepository;
import top.codeflux.resumeMate.persistence.SkillRepository;
import top.codeflux.resumeMate.service.storage.ResumeStorageRouter;
import top.codeflux.resumeMate.service.storage.ResumeStorageService;
import top.codeflux.resumeMate.service.storage.ResumeStorageService.StorageResult;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ResumeDataService {

    private static final Pattern MOBILE_PHONE_PATTERN = Pattern.compile("(?<!\\d)(1[3-9]\\d)\\d{4}(\\d{4})(?!\\d)");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("([A-Za-z0-9._%+-]{1,3})[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("(?<![0-9Xx])(\\d{6})\\d{8}(\\d{3}[0-9Xx])(?![0-9Xx])");
    private static final Pattern IM_ACCOUNT_PATTERN = Pattern.compile("(?i)(QQ|微信|Wechat|WeChat|wx|WX)[:：\\s]*([A-Za-z0-9_-]{4,})");

    private final ProfileRepository profileRepository;
    private final ProjectRepository projectRepository;
    private final SkillRepository skillRepository;
    private final HistoryRepository historyRepository;
    private final GeneratedResumeRepository generatedResumeRepository;
    private final ResumeDocumentRepository resumeDocumentRepository;
    private final PdfExportService pdfExportService;
    private final ResumeStorageService resumeStorageService;
    private final QrCodeService qrCodeService;
    private final ResumeTextExtractionService resumeTextExtractionService;
    private final ResumeRagService resumeRagService;
    private final ResumeThumbnailService resumeThumbnailService;
    private final RedisSupportService redisSupportService;
    private final ResumeContactAccessService resumeContactAccessService;
    private final PointService pointService;

    public ResumeDataService(
            ProfileRepository profileRepository,
            ProjectRepository projectRepository,
            SkillRepository skillRepository,
            HistoryRepository historyRepository,
            GeneratedResumeRepository generatedResumeRepository,
            ResumeDocumentRepository resumeDocumentRepository,
            PdfExportService pdfExportService,
            ResumeStorageRouter resumeStorageService,
            QrCodeService qrCodeService,
            ResumeTextExtractionService resumeTextExtractionService,
            ResumeRagService resumeRagService,
            ResumeThumbnailService resumeThumbnailService,
            RedisSupportService redisSupportService,
            ResumeContactAccessService resumeContactAccessService,
            PointService pointService
    ) {
        this.profileRepository = profileRepository;
        this.projectRepository = projectRepository;
        this.skillRepository = skillRepository;
        this.historyRepository = historyRepository;
        this.generatedResumeRepository = generatedResumeRepository;
        this.resumeDocumentRepository = resumeDocumentRepository;
        this.pdfExportService = pdfExportService;
        this.resumeStorageService = resumeStorageService;
        this.qrCodeService = qrCodeService;
        this.resumeTextExtractionService = resumeTextExtractionService;
        this.resumeRagService = resumeRagService;
        this.resumeThumbnailService = resumeThumbnailService;
        this.redisSupportService = redisSupportService;
        this.resumeContactAccessService = resumeContactAccessService;
        this.pointService = pointService;
    }

    public DashboardData getDashboard() {
        return new DashboardData(
                List.of(
                        new DashboardStat("简历生成次数", String.valueOf(historyRepository.count()), "次", "file-copy", "blue"),
                        new DashboardStat("平均匹配得分", String.valueOf(historyRepository.averageScore()), "分", "chart", "cyan"),
                        new DashboardStat("已维护项目", String.valueOf(projectRepository.count()), "个", "work", "orange")
                ),
                List.of(
                        new QuickAction("填写个人信息", "完善基础信息，奠定简历基石", "user", "personal", false),
                        new QuickAction("维护项目经历", "结构化记录核心工作与项目成果", "work", "projects", false),
                        new QuickAction("填写技能信息", "盘点专业技能，建立个人能力标签", "brain", "skills", false),
                        new QuickAction("岗位 JD 分析", "解析目标职位核心诉求", "clipboard-search", "jd", false),
                        new QuickAction("AI一键分析", "分析当前填写内容并生成优化建议", "sparkle", "analyze-current", true),
                        new QuickAction("岗位匹配分析", "评估你的简历与JD的契合度", "radar", "match", false),
                        new QuickAction("简历优化建议", "获取内容润色与结构建议", "sync", "optimize", false),
                        new QuickAction("我的简历", "查看、下载和管理已生成简历", "document", "resumes", false)
                )
        );
    }

    public List<ProjectExperience> getProjects() {
        return projectRepository.findAll();
    }

    public ProjectExperience saveProject(ProjectExperience request) {
        ProjectExperience saved = normalizeProject(request);
        return projectRepository.save(saved);
    }

    public void deleteProject(String id) {
        projectRepository.delete(id);
    }

    public List<SkillGroup> getSkillGroups() {
        return skillRepository.findGroups();
    }

    public List<SkillGroup> saveSkill(SkillCommand command) {
        SkillCommand value = command == null ? new SkillCommand("", "", "", 0, "") : command;
        int percent = percentOf(value.percent());
        SkillItem skill = new SkillItem(
                clean(value.name()),
                choose(value.level(), levelOf(percent)),
                percent
        );
        if (skill.name().isBlank()) {
            return getSkillGroups();
        }
        String category = choose(value.category(), "其他");
        if (category.startsWith("选择")) {
            category = "其他";
        }
        return skillRepository.saveSkill(category, iconOf(category), skill);
    }

    public List<TemplateOption> getTemplates() {
        return List.of(
                new TemplateOption("简洁模板", "排版清晰，重点突出，适用于大多数传统行业与日常求职。", "document", true),
                new TemplateOption("技术岗模板", "使用 LapisCV Markdown 模板，适合技术岗位投递。", "code", false),
                new TemplateOption("应届生模板", "侧重校园经历、获奖情况与学术研究，弥补工作经验不足。", "school", false)
        );
    }

    public ResumeDocumentData getGeneratedResume() {
        return buildResumeFromCurrentData(null);
    }

    public ResumeDocumentData getPreviewResume() {
        return generatedResumeRepository.findDefault().orElseGet(this::getGeneratedResume);
    }

    public ResumeDocumentData buildResumeFromCurrentData(String targetRole) {
        PersonalProfile profile = getProfile();
        List<Education> educations = educationsOf(profile, getEducations());
        return new ResumeDocumentData(
                clean(profile.name()),
                clean(targetRole),
                contactsOf(profile),
                clean(profile.introduction()),
                skillsOf(getSkillGroups()),
                projectsOf(getProjects()),
                List.of(),
                firstEducation(educations),
                educations,
                clean(profile.photoUrl()),
                clean(profile.photoStorageKey())
        );
    }

    public ResumeDocumentData saveGeneratedResume(ResumeDocumentData resume) {
        return generatedResumeRepository.saveDefault(sanitizeResume(resume));
    }

    public ResumeArchive archiveGeneratedResume(ResumeDocumentData resume, String templateTitle, String position) {
        return archiveGeneratedResume(resume, templateTitle, position, "");
    }

    public ResumeArchive archiveGeneratedResume(ResumeDocumentData resume, String templateTitle, String position, String documentName) {
        ResumeDocumentData sanitizedResume = sanitizeResume(resume);
        String id = "resume-" + UUID.randomUUID();
        String resolvedPosition = choose(position, sanitizedResume.title());
        String resolvedName = choose(documentName, choose(sanitizedResume.name(), resolvedPosition));
        String fileName = safeFilename(resolvedName + "_" + resolvedPosition) + ".pdf";
        byte[] pdf = pdfExportService.exportResume(sanitizedResume, clean(templateTitle));
        StorageResult storage = resumeStorageService.upload(id + "/" + fileName, pdf, "application/pdf");
        storePdfThumbnail(id, pdf);
        storePublicPdfThumbnail(id, pdf);
        storePublicPdf(id, pdf);
        ResumeArchive archive = new ResumeArchive(
                id,
                resolvedName,
                resolvedPosition,
                clean(templateTitle),
                fileName,
                storage.storageType(),
                storage.storageKey(),
                storage.fileUrl(),
                false,
                "generated",
                "application/pdf",
                null,
                "",
                "",
                sanitizedResume,
                0,
                0,
                0,
                0
        );
        ResumeArchive saved = resumeDocumentRepository.save(archive);
        resumeRagService.rememberResumeArchive(saved, resumeKnowledgeText(sanitizedResume));
        pointService.tryRewardTask("GENERATE_RESUME");
        return saved;
    }

    public ResumeArchive uploadResumeArchive(byte[] content, String originalFilename, String contentType, String documentName, String position) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        if (content.length > 20 * 1024 * 1024) {
            throw new IllegalArgumentException("上传文件不能超过 20MB");
        }
        String filename = safeUploadedFilename(originalFilename);
        String resolvedContentType = clean(contentType);
        if (resolvedContentType.isBlank() || "application/octet-stream".equalsIgnoreCase(resolvedContentType)) {
            resolvedContentType = contentTypeOf(filename);
        }
        if (!isAllowedResumeFile(filename, resolvedContentType)) {
            throw new IllegalArgumentException("仅支持 PDF、DOCX、TXT 或 Markdown 简历文件");
        }
        String id = "resume-" + UUID.randomUUID();
        StorageResult storage = resumeStorageService.upload(id + "/" + filename, content, resolvedContentType);
        String rawText = resumeTextExtractionService.extract(content, filename, resolvedContentType);
        if (isPdfFile(filename, resolvedContentType)) {
            storePdfThumbnail(id, content);
            storePublicPdfThumbnail(id, content);
            storePublicPdf(id, content);
        }
        String resolvedPosition = clean(position);
        ResumeArchive archive = new ResumeArchive(
                id,
                choose(documentName, removeExtension(filename)),
                resolvedPosition,
                "用户上传",
                filename,
                storage.storageType(),
                storage.storageKey(),
                storage.fileUrl(),
                false,
                "uploaded",
                resolvedContentType,
                pendingResumeReview(resolvedPosition),
                "",
                "",
                null,
                0,
                0,
                0,
                0
        );
        ResumeArchive saved = resumeDocumentRepository.saveUploaded(archive, rawText);
        resumeRagService.rememberResumeArchive(saved, rawText);
        pointService.tryRewardTask("UPLOAD_RESUME");
        return saved;
    }

    private ResumeReview pendingResumeReview(String position) {
        return new ResumeReview(
                "评分排队中",
                0,
                "简历已上传，正在根据“" + choose(position, "通用岗位") + "”进行评分。",
                List.of(),
                List.of("后台评分完成后会自动更新结果，请稍候。"),
                List.of()
        );
    }

    public List<ResumeArchive> getResumeArchives() {
        return resumeDocumentRepository.findAll();
    }

    public ResumeArchive getResumeArchive(String id) {
        return resumeDocumentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("简历不存在: " + id));
    }

    public ResumeArchive updateResumeArchive(String id, ResumeArchive request) {
        ResumeArchive current = getResumeArchive(id);
        ResumeDocumentData resume = request == null || request.resume() == null
                ? current.resume()
                : sanitizeResume(request.resume());
        String templateTitle = choose(request == null ? "" : request.templateTitle(), current.templateTitle());
        String position = choose(request == null ? "" : request.position(), current.position());
        String name = choose(request == null ? "" : request.name(), current.name());
        boolean publicVisible = request == null || request.publicVisible() == null
                ? Boolean.TRUE.equals(current.publicVisible())
                : Boolean.TRUE.equals(request.publicVisible());
        boolean reviewInputsChanged = !Objects.equals(clean(position), clean(current.position()))
                || (!isUploadedArchive(current) && !Objects.equals(resume, current.resume()));
        ResumeReview review = reviewInputsChanged ? null : current.review();
        if (isUploadedArchive(current)) {
            ResumeArchive updated = resumeDocumentRepository.save(new ResumeArchive(
                    id,
                    name,
                    position,
                    current.templateTitle(),
                    current.fileName(),
                    current.storageType(),
                    current.storageKey(),
                    current.fileUrl(),
                    publicVisible,
                    current.sourceType(),
                    current.contentType(),
                    review,
                    current.createdAt(),
                    current.updatedAt(),
                    current.resume(),
                    current.viewCount(),
                    current.likeCount(),
                    current.favoriteCount(),
                    current.commentCount()
            ));
            resumeRagService.rememberResumeArchive(updated, getResumeArchiveRawText(id));
            invalidateCommunityCacheIfPublicChanged(current, publicVisible);
            rewardPublicResumeIfNeeded(current, publicVisible);
            return updated;
        }
        byte[] pdf = pdfExportService.exportResume(resume, templateTitle);
        String fileName = safeFilename(name + "_" + position) + ".pdf";
        StorageResult storage = resumeStorageService.upload(id + "/" + fileName, pdf, "application/pdf");
        storePdfThumbnail(id, pdf);
        storePublicPdfThumbnail(id, pdf);
        storePublicPdf(id, pdf);
        if (!current.storageKey().equals(storage.storageKey())) {
            resumeStorageService.delete(current.storageKey());
        }
        ResumeArchive updated = new ResumeArchive(
                id,
                name,
                position,
                templateTitle,
                fileName,
                storage.storageType(),
                storage.storageKey(),
                storage.fileUrl(),
                publicVisible,
                current.sourceType(),
                current.contentType(),
                review,
                current.createdAt(),
                current.updatedAt(),
                resume,
                current.viewCount(),
                current.likeCount(),
                current.favoriteCount(),
                current.commentCount()
        );
        ResumeArchive saved = resumeDocumentRepository.save(updated);
        resumeRagService.rememberResumeArchive(saved, resumeKnowledgeText(resume));
        invalidateCommunityCacheIfPublicChanged(current, publicVisible);
        rewardPublicResumeIfNeeded(current, publicVisible);
        return saved;
    }

    public ResumeArchive getPublicResumeArchive(String id) {
        resumeDocumentRepository.incrementPublicViewCount(id);
        return redactPublicArchive(requirePublicArchive(id));
    }

    public boolean isPublicUploadedResumeArchive(String id) {
        return isUploadedArchive(requirePublicArchive(id));
    }

    public boolean isPublicPdfArchive(String id) {
        return isPdfArchive(requirePublicArchive(id));
    }

    public byte[] readPublicResumeArchiveFile(String id) {
        ResumeArchive archive = requirePublicArchive(id);
        if (!isPdfArchive(archive)) {
            throw new IllegalArgumentException("只有 PDF 简历支持在线预览");
        }
        byte[] original = resumeStorageService.read(archive.storageKey());
        if (resumeContactAccessService.canViewContacts(id)) {
            return original;
        }
        return readPublicMaskedPdf(id, archive, original);
    }

    public byte[] readPublicResumeArchiveThumbnail(String id) {
        ResumeArchive archive = requirePublicArchive(id);
        if (!isPdfArchive(archive)) {
            throw new IllegalArgumentException("只有 PDF 简历支持真实图片缩略图");
        }
        return readPublicPdfThumbnail(id, archive);
    }

    public String getPublicResumeArchiveRawText(String id) {
        ResumeArchive archive = requirePublicArchive(id);
        String rawText = resumeDocumentRepository.findPublicRawTextById(id).orElse("");
        return resumeContactAccessService.canViewContacts(id) ? rawText : maskPrivateResumeText(rawText);
    }

    public ResumeContactAccess getPublicResumeContactAccess(String id) {
        return resumeContactAccessService.getStatus(id);
    }

    public ResumeContactAccess requestResumeContactAccess(String id) {
        return resumeContactAccessService.request(id);
    }

    public ResumeContactAccess approveResumeContactAccess(String id, String notificationId) {
        return resumeContactAccessService.approve(id, notificationId);
    }

    public ResumeShare shareResumeArchive(String id, String publicBaseUrl) {
        ResumeArchive current = getResumeArchive(id);
        ResumeArchive publicArchive = Boolean.TRUE.equals(current.publicVisible())
                ? current
                : resumeDocumentRepository.save(new ResumeArchive(
                        current.id(),
                        current.name(),
                        current.position(),
                        current.templateTitle(),
                        current.fileName(),
                        current.storageType(),
                        current.storageKey(),
                        current.fileUrl(),
                        true,
                        current.sourceType(),
                        current.contentType(),
                        current.review(),
                        current.createdAt(),
                        current.updatedAt(),
                        current.resume(),
                        current.viewCount(),
                        current.likeCount(),
                        current.favoriteCount(),
                        current.commentCount()
                ));
        if (!Boolean.TRUE.equals(current.publicVisible())) {
            invalidateCommunityCache();
        }
        String url = normalizeBaseUrl(publicBaseUrl) + "/share/resumes/" + publicArchive.id();
        String qrCodeImage = "data:image/png;base64," + Base64.getEncoder().encodeToString(qrCodeService.generatePng(url));
        return new ResumeShare(publicArchive.id(), url, qrCodeImage);
    }

    public byte[] readResumeArchivePdf(String id) {
        ResumeArchive archive = getResumeArchive(id);
        return resumeStorageService.read(archive.storageKey());
    }

    public String getResumeArchiveRawText(String id) {
        return resumeDocumentRepository.findRawTextById(id).orElse("");
    }

    private ResumeArchive requirePublicArchive(String id) {
        return resumeDocumentRepository.findPublicById(id)
                .orElseThrow(() -> new IllegalArgumentException("该简历未公开或不存在"));
    }

    public ResumeArchive saveResumeReview(String id, ResumeReview review) {
        ResumeArchive current = getResumeArchive(id);
        ResumeArchive updated = resumeDocumentRepository.updateReview(id, review);
        if (Boolean.TRUE.equals(current.publicVisible())) {
            invalidateCommunityCache();
        }
        return updated;
    }

    public List<ResumeDocumentRepository.PendingReview> recoverPendingResumeReviews() {
        return resumeDocumentRepository.recoverPendingReviews(100);
    }

    public boolean claimResumeReview(String id, String userId) {
        return resumeDocumentRepository.claimPendingReview(id, userId);
    }

    public boolean requeueResumeReview(String id, String userId) {
        return resumeDocumentRepository.requeuePendingReview(id, userId);
    }

    public boolean failResumeReview(String id, String userId, ResumeReview review) {
        return resumeDocumentRepository.failPendingReview(id, userId, review);
    }

    public void deleteResumeArchive(String id) {
        ResumeArchive archive = getResumeArchive(id);
        resumeRagService.forgetResumeArchive(id);
        resumeContactAccessService.deleteForResume(id);
        resumeDocumentRepository.delete(id);
        resumeStorageService.delete(archive.storageKey());
        resumeStorageService.delete(thumbnailStorageKey(archive));
        resumeStorageService.delete(publicThumbnailStorageKey(archive));
        resumeStorageService.delete(publicPdfStorageKey(archive));
        if (Boolean.TRUE.equals(archive.publicVisible())) {
            invalidateCommunityCache();
        }
    }

    public List<HistoryRecord> getHistoryRecords() {
        return historyRepository.findAll();
    }

    public HistoryRecord saveHistoryRecord(HistoryRecord request) {
        HistoryRecord value = request == null
                ? new HistoryRecord("", "", "", "", 0, "", "", "", "", null)
                : request;
        HistoryRecord saved = new HistoryRecord(
                choose(value.id(), "history-" + UUID.randomUUID()),
                choose(value.name(), filenameOf(value.resume())),
                clean(value.version()),
                clean(value.target()),
                Math.max(value.score(), 0),
                clean(value.status()),
                clean(value.time()),
                choose(value.icon(), "document"),
                choose(value.tone(), "blue"),
                value.resume() == null ? null : sanitizeResume(value.resume())
        );
        return historyRepository.save(saved);
    }

    public void deleteHistoryRecord(String id) {
        historyRepository.delete(id);
    }

    public PersonalProfile getProfile() {
        return withRenderablePhoto(profileRepository.findDefault().orElseGet(this::emptyProfile));
    }

    public PersonalProfile saveProfile(PersonalProfile request) {
        PersonalProfile value = request == null ? emptyProfile() : request;
        PersonalProfile current = profileRepository.findDefault().orElseGet(this::emptyProfile);
        PersonalProfile saved = new PersonalProfile(
                clean(value.name()),
                cleanSelect(value.gender()),
                clean(value.birthDate()),
                clean(value.phone()),
                clean(value.email()),
                cleanSelect(value.education()),
                "",
                clean(value.introduction()),
                clean(current.photoUrl()),
                clean(current.photoStorageType()),
                clean(current.photoStorageKey()),
                clean(current.photoContentType()),
                clean(current.avatarUrl()),
                clean(current.avatarStorageType()),
                clean(current.avatarStorageKey()),
                clean(current.avatarContentType())
        );
        PersonalProfile persisted = withRenderablePhoto(profileRepository.saveDefault(saved));
        if (isCompleteProfile(persisted)) {
            pointService.tryRewardTask("PROFILE_COMPLETE");
        }
        return persisted;
    }

    public PersonalProfile saveProfilePhoto(byte[] content, String originalFilename, String contentType) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("上传照片不能为空");
        }
        String safeContentType = contentType == null || contentType.isBlank() ? "image/jpeg" : contentType;
        if (!safeContentType.startsWith("image/")) {
            throw new IllegalArgumentException("只允许上传图片文件");
        }
        PersonalProfile current = profileRepository.findDefault().orElseGet(this::emptyProfile);
        String objectName = "profile/default/" + UUID.randomUUID() + extensionOf(originalFilename, safeContentType);
        StorageResult storage = resumeStorageService.upload(objectName, content, safeContentType);
        if (!clean(current.photoStorageKey()).isBlank()) {
            resumeStorageService.delete(current.photoStorageKey());
        }
        PersonalProfile saved = new PersonalProfile(
                clean(current.name()),
                clean(current.gender()),
                clean(current.birthDate()),
                clean(current.phone()),
                clean(current.email()),
                clean(current.education()),
                "",
                clean(current.introduction()),
                clean(storage.fileUrl()),
                clean(storage.storageType()),
                clean(storage.storageKey()),
                safeContentType,
                clean(current.avatarUrl()),
                clean(current.avatarStorageType()),
                clean(current.avatarStorageKey()),
                clean(current.avatarContentType())
        );
        return withRenderablePhoto(profileRepository.saveDefault(saved));
    }

    public PersonalProfile saveProfileAvatar(byte[] content, String originalFilename, String contentType) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("上传头像不能为空");
        }
        String safeContentType = contentType == null || contentType.isBlank() ? "image/jpeg" : contentType;
        if (!safeContentType.startsWith("image/")) {
            throw new IllegalArgumentException("只允许上传图片文件");
        }
        PersonalProfile current = profileRepository.findDefault().orElseGet(this::emptyProfile);
        String objectName = "profile/avatar/default/" + UUID.randomUUID() + extensionOf(originalFilename, safeContentType);
        StorageResult storage = resumeStorageService.upload(objectName, content, safeContentType);
        if (!clean(current.avatarStorageKey()).isBlank()) {
            resumeStorageService.delete(current.avatarStorageKey());
        }
        PersonalProfile saved = new PersonalProfile(
                clean(current.name()),
                clean(current.gender()),
                clean(current.birthDate()),
                clean(current.phone()),
                clean(current.email()),
                clean(current.education()),
                "",
                clean(current.introduction()),
                clean(current.photoUrl()),
                clean(current.photoStorageType()),
                clean(current.photoStorageKey()),
                clean(current.photoContentType()),
                clean(storage.fileUrl()),
                clean(storage.storageType()),
                clean(storage.storageKey()),
                safeContentType
        );
        return withRenderablePhoto(profileRepository.saveDefault(saved));
    }

    public byte[] readProfilePhoto() {
        PersonalProfile current = profileRepository.findDefault().orElseGet(this::emptyProfile);
        if (clean(current.photoStorageKey()).isBlank()) {
            throw new IllegalArgumentException("尚未上传照片");
        }
        return resumeStorageService.read(current.photoStorageKey());
    }

    public byte[] readProfileAvatar() {
        PersonalProfile current = profileRepository.findDefault().orElseGet(this::emptyProfile);
        if (clean(current.avatarStorageKey()).isBlank()) {
            throw new IllegalArgumentException("尚未上传头像");
        }
        return resumeStorageService.read(current.avatarStorageKey());
    }

    public PublicImage readPublicAvatar(String userId) {
        ProfileRepository.StoredAvatar avatar = profileRepository.findAvatarByUserId(userId)
                .filter(value -> !clean(value.storageKey()).isBlank())
                .orElseThrow(() -> new IllegalArgumentException("头像不存在"));
        byte[] content = resumeStorageService.read(avatar.storageKey());
        return new PublicImage(content, publicImageContentType(avatar.contentType()));
    }

    public List<EducationExperience> getEducations() {
        return profileRepository.findEducationExperiences();
    }

    public List<EducationExperience> saveEducations(List<EducationExperience> request) {
        List<EducationExperience> values = request == null ? List.of() : request;
        List<EducationExperience> saved = new ArrayList<>();
        for (EducationExperience value : values) {
            EducationExperience normalized = normalizeEducation(value);
            if (hasEducationContent(normalized)) {
                saved.add(normalized);
            }
        }
        return profileRepository.saveEducationExperiences(saved);
    }

    private ProjectExperience normalizeProject(ProjectExperience request) {
        ProjectExperience value = request == null
                ? new ProjectExperience("", "", "", "", List.of(), "", List.of(), List.of())
                : request;
        return new ProjectExperience(
                choose(value.id(), "project-" + UUID.randomUUID()),
                clean(value.name()),
                clean(value.role()),
                clean(value.period()),
                cleanList(value.tags()),
                clean(value.description()),
                cleanList(value.responsibilities()),
                cleanList(value.highlights())
        );
    }

    private ResumeDocumentData sanitizeResume(ResumeDocumentData resume) {
        if (resume == null) {
            return emptyResume();
        }
        List<Education> educations = sanitizeEducations(resume);
        return new ResumeDocumentData(
                clean(resume.name()),
                clean(resume.title()),
                cleanList(resume.contacts()),
                clean(resume.summary()),
                cleanList(resume.skills()),
                resume.projects() == null ? List.of() : resume.projects(),
                resume.work() == null ? List.of() : resume.work(),
                firstEducation(educations),
                educations,
                clean(resume.photoUrl()),
                clean(resume.photoStorageKey())
        );
    }

    private List<String> contactsOf(PersonalProfile profile) {
        List<String> contacts = new ArrayList<>();
        appendIfPresent(contacts, profile.phone());
        appendIfPresent(contacts, profile.email());
        return List.copyOf(contacts);
    }

    private List<String> skillsOf(List<SkillGroup> groups) {
        return groups.stream()
                .map(SkillGroup::skills)
                .flatMap(List::stream)
                .map(this::formatSkill)
                .filter(value -> !value.isBlank())
                .toList();
    }

    private List<ProjectItem> projectsOf(List<ProjectExperience> projects) {
        return projects.stream().map(this::toProjectItem).toList();
    }

    private ProjectItem toProjectItem(ProjectExperience project) {
        List<String> bullets = new ArrayList<>();
        appendIfPresent(bullets, project.description());
        bullets.addAll(cleanList(project.responsibilities()));
        bullets.addAll(cleanList(project.highlights()));
        return new ProjectItem(
                clean(project.name()),
                clean(project.role()),
                clean(project.period()),
                List.copyOf(bullets)
        );
    }

    private Education educationOf(String fallbackDegree, EducationExperience education) {
        if (education == null) {
            return new Education("", "", "");
        }
        String major = clean(education.major());
        String degree = choose(education.degree(), fallbackDegree);
        if (!degree.isBlank() && !major.contains(degree)) {
            major = major.isBlank() ? degree : major + " · " + degree;
        }
        return new Education(
                clean(education.school()),
                major,
                periodOf(education)
        );
    }

    private List<Education> educationsOf(PersonalProfile profile, List<EducationExperience> educations) {
        List<EducationExperience> values = educations == null ? List.of() : educations;
        String fallbackDegree = values.size() <= 1 ? profile.education() : "";
        List<Education> result = values.stream()
                .map(value -> educationOf(fallbackDegree, value))
                .filter(this::hasRenderedEducationContent)
                .toList();
        return result.isEmpty() ? List.of(new Education("", "", "")) : result;
    }

    private Education firstEducation(List<Education> educations) {
        if (educations == null || educations.isEmpty()) {
            return new Education("", "", "");
        }
        return educations.get(0);
    }

    private List<Education> sanitizeEducations(ResumeDocumentData resume) {
        List<Education> values = resume.educations() == null ? List.of() : resume.educations();
        List<Education> result = values.stream()
                .map(value -> new Education(
                        clean(value == null ? "" : value.school()),
                        clean(value == null ? "" : value.major()),
                        clean(value == null ? "" : value.period())
                ))
                .filter(this::hasRenderedEducationContent)
                .toList();
        if (result.isEmpty() && resume.education() != null) {
            Education fallback = new Education(
                    clean(resume.education().school()),
                    clean(resume.education().major()),
                    clean(resume.education().period())
            );
            if (hasRenderedEducationContent(fallback)) {
                result = List.of(fallback);
            }
        }
        return result.isEmpty() ? List.of(new Education("", "", "")) : result;
    }

    private EducationExperience normalizeEducation(EducationExperience value) {
        EducationExperience source = value == null ? emptyEducation() : value;
        return new EducationExperience(
                choose(source.id(), "education-" + UUID.randomUUID()),
                clean(source.school()),
                clean(source.major()),
                clean(source.degree()),
                clean(source.startDate()),
                clean(source.endDate()),
                clean(source.description())
        );
    }

    private boolean hasEducationContent(EducationExperience education) {
        return education != null && (!clean(education.school()).isBlank()
                || !clean(education.major()).isBlank()
                || !clean(education.degree()).isBlank()
                || !clean(education.startDate()).isBlank()
                || !clean(education.endDate()).isBlank()
                || !clean(education.description()).isBlank());
    }

    private boolean hasRenderedEducationContent(Education education) {
        return education != null && (!clean(education.school()).isBlank()
                || !clean(education.major()).isBlank()
                || !clean(education.period()).isBlank());
    }

    private String periodOf(EducationExperience education) {
        String startDate = clean(education.startDate());
        String endDate = clean(education.endDate());
        if (!startDate.isBlank() && !endDate.isBlank()) {
            return startDate + " - " + endDate;
        }
        return startDate.isBlank() ? endDate : startDate;
    }

    private String filenameOf(ResumeDocumentData resume) {
        if (resume == null) {
            return "resume.pdf";
        }
        String base = choose(resume.title(), resume.name());
        return (base.isBlank() ? "resume" : base) + ".pdf";
    }

    private String resumeKnowledgeText(ResumeDocumentData resume) {
        if (resume == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        appendLine(builder, "姓名", resume.name());
        appendLine(builder, "目标岗位", resume.title());
        appendLine(builder, "联系方式", String.join("，", cleanList(resume.contacts())));
        appendLine(builder, "个人总结", resume.summary());
        appendLine(builder, "技能", String.join("，", cleanList(resume.skills())));
        if (resume.educations() != null && !resume.educations().isEmpty()) {
            for (Education education : resume.educations()) {
                appendLine(builder, "教育经历", clean(education.school()) + " " + clean(education.major()) + " " + clean(education.period()));
            }
        } else if (resume.education() != null) {
            appendLine(builder, "教育经历", clean(resume.education().school()) + " " + clean(resume.education().major()) + " " + clean(resume.education().period()));
        }
        if (resume.projects() != null) {
            for (ProjectItem project : resume.projects()) {
                appendLine(builder, "项目", clean(project.name()) + " " + clean(project.role()) + " " + clean(project.period()));
                for (String bullet : cleanList(project.bullets())) {
                    appendLine(builder, "项目要点", bullet);
                }
            }
        }
        if (resume.work() != null) {
            for (var work : resume.work()) {
                appendLine(builder, "工作经历", clean(work.company()) + " " + clean(work.role()) + " " + clean(work.period()));
                for (String bullet : cleanList(work.bullets())) {
                    appendLine(builder, "工作要点", bullet);
                }
            }
        }
        return builder.toString();
    }

    private void appendLine(StringBuilder builder, String label, String value) {
        String text = clean(value);
        if (!text.isBlank()) {
            builder.append(label).append("：").append(text).append('\n');
        }
    }

    private String safeFilename(String value) {
        String text = clean(value).replaceAll("[\\\\/:*?\"<>|]", "_");
        return text.isBlank() ? "resume" : text;
    }

    private String safeUploadedFilename(String value) {
        String name = clean(value).replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\\\/:*?\"<>|]", "_");
        return name.isBlank() ? "uploaded-resume.pdf" : name;
    }

    private String removeExtension(String filename) {
        String value = clean(filename);
        int dot = value.lastIndexOf('.');
        return dot > 0 ? value.substring(0, dot) : value;
    }

    private String contentTypeOf(String filename) {
        String value = clean(filename).toLowerCase();
        if (value.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (value.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        if (value.endsWith(".txt")) {
            return "text/plain";
        }
        if (value.endsWith(".md")) {
            return "text/markdown";
        }
        return "application/octet-stream";
    }

    private boolean isAllowedResumeFile(String filename, String contentType) {
        String lowerName = clean(filename).toLowerCase();
        String lowerType = clean(contentType).toLowerCase();
        return lowerName.endsWith(".pdf")
                || lowerName.endsWith(".docx")
                || lowerName.endsWith(".txt")
                || lowerName.endsWith(".md")
                || lowerType.contains("pdf")
                || lowerType.contains("wordprocessingml")
                || lowerType.startsWith("text/");
    }

    private boolean isUploadedArchive(ResumeArchive archive) {
        return archive != null && "uploaded".equalsIgnoreCase(clean(archive.sourceType()));
    }

    private String maskPrivateResumeText(String value) {
        String text = clean(value);
        if (text.isBlank()) {
            return "";
        }
        text = MOBILE_PHONE_PATTERN.matcher(text).replaceAll("$1****$2");
        text = ID_CARD_PATTERN.matcher(text).replaceAll("$1********$2");
        text = IM_ACCOUNT_PATTERN.matcher(text).replaceAll("$1：******");
        return maskEmails(text);
    }

    private String maskEmails(String value) {
        Matcher matcher = EMAIL_PATTERN.matcher(value);
        StringBuffer masked = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(masked, Matcher.quoteReplacement(matcher.group(1) + "***" + matcher.group(2)));
        }
        matcher.appendTail(masked);
        return masked.toString();
    }

    private boolean isPdfArchive(ResumeArchive archive) {
        if (archive == null) {
            return false;
        }
        return isPdfFile(archive.fileName(), archive.contentType());
    }

    private boolean isPdfFile(String fileName, String contentType) {
        String lowerType = clean(contentType).toLowerCase();
        String lowerName = clean(fileName).toLowerCase();
        return lowerType.contains("pdf") || lowerName.endsWith(".pdf");
    }

    private void storePdfThumbnail(String resumeId, byte[] pdf) {
        byte[] thumbnail = resumeThumbnailService.renderPdfFirstPage(resumeId, pdf);
        resumeStorageService.upload(thumbnailObjectName(resumeId), thumbnail, "image/png");
    }

    private void storePublicPdfThumbnail(String resumeId, byte[] pdf) {
        byte[] thumbnail = resumeThumbnailService.renderMaskedPdfFirstPage(resumeId, pdf);
        resumeStorageService.upload(publicThumbnailObjectName(resumeId), thumbnail, "image/png");
    }

    private void storePublicPdf(String resumeId, byte[] pdf) {
        byte[] maskedPdf = resumeThumbnailService.renderMaskedPdf(pdf);
        resumeStorageService.upload(publicPdfObjectName(resumeId), maskedPdf, "application/pdf");
    }

    private byte[] readPublicMaskedPdf(String id, ResumeArchive archive, byte[] originalPdf) {
        String publicPdfKey = publicPdfStorageKey(archive);
        try {
            return resumeStorageService.read(publicPdfKey);
        } catch (RuntimeException missingPublicPdf) {
            byte[] maskedPdf = resumeThumbnailService.renderMaskedPdf(originalPdf);
            resumeStorageService.upload(publicPdfObjectName(id), maskedPdf, "application/pdf");
            return maskedPdf;
        }
    }

    private byte[] readPublicPdfThumbnail(String id, ResumeArchive archive) {
        String thumbnailKey = publicThumbnailStorageKey(archive);
        try {
            return resumeStorageService.read(thumbnailKey);
        } catch (RuntimeException missingThumbnail) {
            byte[] pdf = resumeStorageService.read(archive.storageKey());
            byte[] thumbnail = resumeThumbnailService.renderMaskedPdfFirstPage(archive.storageKey(), pdf);
            resumeStorageService.upload(publicThumbnailObjectName(id), thumbnail, "image/png");
            return thumbnail;
        }
    }

    private String thumbnailObjectName(String resumeId) {
        return clean(resumeId) + "/thumbnail.png";
    }

    private String publicThumbnailObjectName(String resumeId) {
        return clean(resumeId) + "/public-thumbnail.png";
    }

    private String publicPdfObjectName(String resumeId) {
        return clean(resumeId) + "/public-preview.pdf";
    }

    private String thumbnailStorageKey(ResumeArchive archive) {
        String storageKey = clean(archive == null ? "" : archive.storageKey()).replace("\\", "/");
        int slash = storageKey.lastIndexOf('/');
        if (slash >= 0) {
            return storageKey.substring(0, slash + 1) + "thumbnail.png";
        }
        return thumbnailObjectName(archive == null ? "" : archive.id());
    }

    private String publicThumbnailStorageKey(ResumeArchive archive) {
        String storageKey = clean(archive == null ? "" : archive.storageKey()).replace("\\", "/");
        int slash = storageKey.lastIndexOf('/');
        if (slash >= 0) {
            return storageKey.substring(0, slash + 1) + "public-thumbnail.png";
        }
        return publicThumbnailObjectName(archive == null ? "" : archive.id());
    }

    private String publicPdfStorageKey(ResumeArchive archive) {
        String storageKey = clean(archive == null ? "" : archive.storageKey()).replace("\\", "/");
        int slash = storageKey.lastIndexOf('/');
        if (slash >= 0) {
            return storageKey.substring(0, slash + 1) + "public-preview.pdf";
        }
        return publicPdfObjectName(archive == null ? "" : archive.id());
    }

    private ResumeArchive redactPublicArchive(ResumeArchive archive) {
        if (archive == null || resumeContactAccessService.canViewContacts(archive.id()) || archive.resume() == null) {
            return archive;
        }
        ResumeDocumentData resume = archive.resume();
        List<String> contacts = resume.contacts() == null
                ? List.of()
                : resume.contacts().stream().map(this::maskPrivateResumeText).toList();
        ResumeDocumentData redacted = new ResumeDocumentData(
                maskResumeName(resume.name()),
                resume.title(),
                contacts,
                resume.summary(),
                resume.skills(),
                resume.projects(),
                resume.work(),
                resume.education(),
                resume.educations(),
                resume.photoUrl(),
                resume.photoStorageKey()
        );
        return new ResumeArchive(
                archive.id(),
                "公开简历",
                archive.position(),
                archive.templateTitle(),
                "公开简历.pdf",
                archive.storageType(),
                archive.storageKey(),
                archive.fileUrl(),
                archive.publicVisible(),
                archive.sourceType(),
                archive.contentType(),
                archive.review(),
                archive.createdAt(),
                archive.updatedAt(),
                redacted,
                archive.viewCount(),
                archive.likeCount(),
                archive.favoriteCount(),
                archive.commentCount()
        );
    }

    private String maskResumeName(String value) {
        String text = clean(value);
        if (text.isBlank()) {
            return "匿名用户";
        }
        if (text.length() == 1) {
            return "*";
        }
        return text.substring(0, 1) + "*".repeat(Math.max(1, text.length() - 1));
    }

    private String normalizeBaseUrl(String value) {
        String text = clean(value).replaceAll("/+$", "");
        return text.isBlank() ? "http://localhost:5173" : text;
    }

    private boolean isCompleteProfile(PersonalProfile profile) {
        return profile != null
                && !clean(profile.name()).isBlank()
                && !clean(profile.phone()).isBlank()
                && !clean(profile.email()).isBlank()
                && !clean(profile.education()).isBlank()
                && !clean(profile.introduction()).isBlank();
    }

    private void rewardPublicResumeIfNeeded(ResumeArchive current, boolean nextPublicVisible) {
        if (!Boolean.TRUE.equals(current.publicVisible()) && nextPublicVisible) {
            pointService.tryRewardTask("PUBLIC_RESUME");
        }
    }

    private void invalidateCommunityCacheIfPublicChanged(ResumeArchive current, boolean nextPublicVisible) {
        if (Boolean.TRUE.equals(current.publicVisible()) || nextPublicVisible) {
            invalidateCommunityCache();
        }
    }

    private void invalidateCommunityCache() {
        redisSupportService.deleteByPrefix("community:public-resumes:");
    }

    private String formatSkill(SkillItem skill) {
        if (skill == null || clean(skill.name()).isBlank()) {
            return "";
        }
        String level = clean(skill.level());
        return level.isBlank() ? clean(skill.name()) : clean(skill.name()) + "（" + level + "）";
    }

    private void appendIfPresent(List<String> values, String value) {
        String text = clean(value);
        if (!text.isBlank()) {
            values.add(text);
        }
    }

    private List<String> cleanList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream().map(this::clean).filter(value -> !value.isBlank()).toList();
    }

    private String levelOf(int percent) {
        if (percent >= 85) {
            return "精通";
        }
        if (percent >= 70) {
            return "熟练";
        }
        if (percent >= 50) {
            return "掌握";
        }
        return "熟悉";
    }

    private int percentOf(Integer percent) {
        if (percent == null) {
            return 0;
        }
        return Math.max(0, Math.min(100, percent));
    }

    private String iconOf(String category) {
        if (category.contains("前端")) {
            return "code";
        }
        if (category.contains("后端")) {
            return "server";
        }
        if (category.contains("数据")) {
            return "database";
        }
        return "brain";
    }

    private PersonalProfile emptyProfile() {
        return new PersonalProfile("", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "");
    }

    private EducationExperience emptyEducation() {
        return new EducationExperience("default", "", "", "", "", "", "");
    }

    private ResumeDocumentData emptyResume() {
        Education emptyEducation = new Education("", "", "");
        return new ResumeDocumentData("", "", List.of(), "", List.of(), List.of(), List.of(), emptyEducation, List.of(emptyEducation), "", "");
    }

    private String choose(String candidate, String fallback) {
        String value = clean(candidate);
        return value.isBlank() ? clean(fallback) : value;
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String cleanSelect(String value) {
        String text = clean(value);
        return text.startsWith("请选择") ? "" : text;
    }

    private PersonalProfile withRenderablePhoto(PersonalProfile profile) {
        if (profile == null) {
            return profile;
        }
        String photoUrl = renderImageUrl(profile.photoUrl(), profile.photoStorageKey(), profile.photoContentType());
        String avatarUrl = renderImageUrl(profile.avatarUrl(), profile.avatarStorageKey(), profile.avatarContentType());
        return new PersonalProfile(
                profile.name(),
                profile.gender(),
                profile.birthDate(),
                profile.phone(),
                profile.email(),
                profile.education(),
                "",
                profile.introduction(),
                photoUrl,
                profile.photoStorageType(),
                profile.photoStorageKey(),
                profile.photoContentType(),
                avatarUrl,
                profile.avatarStorageType(),
                profile.avatarStorageKey(),
                profile.avatarContentType()
        );
    }

    private String renderImageUrl(String imageUrl, String storageKey, String contentType) {
        String resolvedUrl = clean(imageUrl);
        if (!resolvedUrl.isBlank() || clean(storageKey).isBlank()) {
            return resolvedUrl;
        }
        try {
            byte[] content = resumeStorageService.read(storageKey);
            String resolvedContentType = choose(contentType, "image/jpeg");
            return "data:" + resolvedContentType + ";base64," + Base64.getEncoder().encodeToString(content);
        } catch (RuntimeException error) {
            return "";
        }
    }

    private String extensionOf(String originalFilename, String contentType) {
        String name = clean(originalFilename);
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            return name.substring(dot).replaceAll("[^A-Za-z0-9.]", "");
        }
        if ("image/png".equalsIgnoreCase(contentType)) {
            return ".png";
        }
        if ("image/webp".equalsIgnoreCase(contentType)) {
            return ".webp";
        }
        return ".jpg";
    }

    private String publicImageContentType(String contentType) {
        return switch (clean(contentType).toLowerCase()) {
            case "image/png" -> "image/png";
            case "image/webp" -> "image/webp";
            case "image/gif" -> "image/gif";
            default -> "image/jpeg";
        };
    }

    public record PublicImage(byte[] content, String contentType) {
    }
}
