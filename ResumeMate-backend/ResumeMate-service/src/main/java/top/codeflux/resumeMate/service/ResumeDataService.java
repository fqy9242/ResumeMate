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
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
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
import java.util.UUID;

@Service
public class ResumeDataService {

    private final ProfileRepository profileRepository;
    private final ProjectRepository projectRepository;
    private final SkillRepository skillRepository;
    private final HistoryRepository historyRepository;
    private final GeneratedResumeRepository generatedResumeRepository;
    private final ResumeDocumentRepository resumeDocumentRepository;
    private final PdfExportService pdfExportService;
    private final ResumeStorageService resumeStorageService;
    private final QrCodeService qrCodeService;

    public ResumeDataService(
            ProfileRepository profileRepository,
            ProjectRepository projectRepository,
            SkillRepository skillRepository,
            HistoryRepository historyRepository,
            GeneratedResumeRepository generatedResumeRepository,
            ResumeDocumentRepository resumeDocumentRepository,
            PdfExportService pdfExportService,
            ResumeStorageRouter resumeStorageService,
            QrCodeService qrCodeService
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

    public ProjectExperience optimizeProject(String id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("项目不存在: " + id));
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

    public List<SkillItem> extractSkills(String targetRole) {
        return List.of();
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
        return new ResumeDocumentData(
                clean(profile.name()),
                clean(targetRole),
                contactsOf(profile),
                clean(profile.introduction()),
                skillsOf(getSkillGroups()),
                projectsOf(getProjects()),
                List.of(),
                educationOf(profile, getEducation()),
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
                "",
                "",
                sanitizedResume
        );
        return resumeDocumentRepository.save(archive);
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
        byte[] pdf = pdfExportService.exportResume(resume, templateTitle);
        String fileName = safeFilename(name + "_" + position) + ".pdf";
        StorageResult storage = resumeStorageService.upload(id + "/" + fileName, pdf, "application/pdf");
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
                request != null && Boolean.TRUE.equals(request.publicVisible()),
                current.createdAt(),
                current.updatedAt(),
                resume
        );
        return resumeDocumentRepository.save(updated);
    }

    public ResumeArchive getPublicResumeArchive(String id) {
        ResumeArchive archive = getResumeArchive(id);
        if (!Boolean.TRUE.equals(archive.publicVisible())) {
            throw new IllegalArgumentException("该简历未公开");
        }
        return archive;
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
                        current.createdAt(),
                        current.updatedAt(),
                        current.resume()
                ));
        String url = normalizeBaseUrl(publicBaseUrl) + "/share/resumes/" + publicArchive.id();
        String qrCodeImage = "data:image/png;base64," + Base64.getEncoder().encodeToString(qrCodeService.generatePng(url));
        return new ResumeShare(publicArchive.id(), url, qrCodeImage);
    }

    public byte[] readResumeArchivePdf(String id) {
        ResumeArchive archive = getResumeArchive(id);
        return resumeStorageService.read(archive.storageKey());
    }

    public void deleteResumeArchive(String id) {
        ResumeArchive archive = getResumeArchive(id);
        resumeDocumentRepository.delete(id);
        resumeStorageService.delete(archive.storageKey());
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
                clean(current.photoContentType())
        );
        return withRenderablePhoto(profileRepository.saveDefault(saved));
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

    public EducationExperience getEducation() {
        return profileRepository.findDefaultEducation().orElseGet(this::emptyEducation);
    }

    public EducationExperience saveEducation(EducationExperience request) {
        EducationExperience value = request == null ? emptyEducation() : request;
        EducationExperience saved = new EducationExperience(
                "default",
                clean(value.school()),
                clean(value.major()),
                clean(value.degree()),
                clean(value.startDate()),
                clean(value.endDate()),
                clean(value.description())
        );
        return profileRepository.saveDefaultEducation(saved);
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
        return new ResumeDocumentData(
                clean(resume.name()),
                clean(resume.title()),
                cleanList(resume.contacts()),
                clean(resume.summary()),
                cleanList(resume.skills()),
                resume.projects() == null ? List.of() : resume.projects(),
                resume.work() == null ? List.of() : resume.work(),
                resume.education() == null ? new Education("", "", "") : resume.education(),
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

    private Education educationOf(PersonalProfile profile, EducationExperience education) {
        String major = clean(education.major());
        String degree = choose(education.degree(), profile.education());
        if (!degree.isBlank() && !major.contains(degree)) {
            major = major.isBlank() ? degree : major + " · " + degree;
        }
        return new Education(
                clean(education.school()),
                major,
                periodOf(education)
        );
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

    private String safeFilename(String value) {
        String text = clean(value).replaceAll("[\\\\/:*?\"<>|]", "_");
        return text.isBlank() ? "resume" : text;
    }

    private String normalizeBaseUrl(String value) {
        String text = clean(value).replaceAll("/+$", "");
        return text.isBlank() ? "http://localhost:5173" : text;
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
        return new PersonalProfile("", "", "", "", "", "", "", "", "", "", "", "");
    }

    private EducationExperience emptyEducation() {
        return new EducationExperience("default", "", "", "", "", "", "");
    }

    private ResumeDocumentData emptyResume() {
        return new ResumeDocumentData("", "", List.of(), "", List.of(), List.of(), List.of(), new Education("", "", ""), "", "");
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
        if (profile == null || clean(profile.photoStorageKey()).isBlank() || !clean(profile.photoUrl()).isBlank()) {
            return profile;
        }
        try {
            byte[] content = resumeStorageService.read(profile.photoStorageKey());
            String contentType = choose(profile.photoContentType(), "image/jpeg");
            String dataUrl = "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(content);
            return new PersonalProfile(
                    profile.name(),
                    profile.gender(),
                    profile.birthDate(),
                    profile.phone(),
                    profile.email(),
                    profile.education(),
                    "",
                    profile.introduction(),
                    dataUrl,
                    profile.photoStorageType(),
                    profile.photoStorageKey(),
                    profile.photoContentType()
            );
        } catch (RuntimeException error) {
            return profile;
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
}
