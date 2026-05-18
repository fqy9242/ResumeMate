package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.AiModels.AdviceStep;
import top.codeflux.resumeMate.domain.AiModels.GenerateResumeRequest;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysis;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysisRequest;
import top.codeflux.resumeMate.domain.AiModels.JdSkill;
import top.codeflux.resumeMate.domain.AiModels.MatchReport;
import top.codeflux.resumeMate.domain.AiModels.MatchMetric;
import top.codeflux.resumeMate.domain.AiModels.OptimizeSuggestion;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;

import java.util.ArrayList;
import java.util.List;

@Service
public class ResumeAiService {

    private final ResumeDataService resumeDataService;

    public ResumeAiService(ResumeDataService resumeDataService) {
        this.resumeDataService = resumeDataService;
    }

    public JdAnalysis analyzeJd(JdAnalysisRequest request) {
        return getSampleJdAnalysis();
    }

    public JdAnalysis getSampleJdAnalysis() {
        return new JdAnalysis(
                "该岗位定位为中高级技术骨干，侧重于复杂前端架构的设计与性能优化。强调对 React/Vue 及其生态的深度掌握，并期望候选人具备良好的跨团队沟通能力和一定的带人经验。核心挑战在于应对高并发场景下的前端性能瓶颈。",
                List.of("前端架构", "性能优化", "React/Vue", "工程化", "Node.js", "团队协作"),
                List.of(
                        new JdSkill("精通 React/Vue 及底层原理", "必须", 100),
                        new JdSkill("复杂应用架构设计经验", "必须", 92),
                        new JdSkill("前端工程化体系建设 (Webpack/Vite)", "重要", 82)
                ),
                List.of("5年以上前端开发经验", "有大型互联网产品主导经验", "本科及以上学历，计算机相关专业"),
                List.of("开源社区活跃贡献者", "熟悉服务端语言 (Node.js/Go等)", "具备团队管理经验 (3人以上)", "良好的英语读写能力")
        );
    }

    public MatchReport getMatchReport() {
        return new MatchReport(
                82,
                "超过 76% 候选人",
                List.of(
                        new MatchMetric("技能匹配度", 85, "code", "cyan"),
                        new MatchMetric("项目匹配度", 78, "folder", "blue"),
                        new MatchMetric("关键词覆盖率", 90, "file-search", "orange")
                ),
                List.of("WebGL 性能优化", "Rust 跨端开发", "微前端架构 (部分符合)"),
                "核心前端框架能力扎实，但在高性能图形渲染（WebGL）方向缺乏实战项目支撑，这可能在筛选环节成为短板。",
                List.of(
                        new AdviceStep("强化架构设计描述", "在「电商重构项目」中，补充关于微前端架构的具体落地细节，强调组件复用率和加载性能的提升数据。"),
                        new AdviceStep("补充技术广度关键词", "JD中多次提到工程化体系建设，建议在技能列表中显式添加 Webpack/Vite 插件开发相关经历。")
                )
        );
    }

    public List<OptimizeSuggestion> getOptimizeSuggestions() {
        return List.of(
                new OptimizeSuggestion(
                        "语言表达",
                        "edit-note",
                        "cyan",
                        "原描述过于口语化，缺乏具体成果和数据支撑。优化后使用了更专业的动词，并补充了量化指标，更具职业说服力。",
                        "负责前端开发，做了很多页面，优化了速度。",
                        "主导核心业务的前端架构与开发，通过懒加载与资源分包策略，提升页面加载性能 30%，显著优化用户体验。"
                ),
                new OptimizeSuggestion(
                        "亮点增强",
                        "star",
                        "peach",
                        "未凸显在团队协作和工具提效方面的贡献。优化后补充了组件封装的成果，突出了技术栈的深度和对团队的业务价值。",
                        "用 React 做了后台管理系统，和后端对接口。",
                        "基于 React 生态从零搭建企业级后台管理系统，抽象并封装 20+ 个通用业务组件，推动团队开发效率提升 40%。"
                ),
                new OptimizeSuggestion(
                        "逻辑重构",
                        "tree",
                        "blue",
                        "技能排列杂乱无章。将硬技能（技术栈）与软技能（综合素质）进行结构化分类，层次更清晰，便于 HR 快速扫描关键信息。",
                        "熟悉 Java，了解数据库，还有沟通能力比较强。",
                        "技术技能：熟练掌握 Java 核心原理及 SpringBoot 等常用框架；精通 MySQL 数据库设计与性能优化。综合能力：具备出色的跨部门沟通与复杂项目协调能力。"
                )
        );
    }

    public ResumeDocumentData generateResume(GenerateResumeRequest request) {
        ResumeDocumentData base = resumeDataService.getGeneratedResume();
        PersonalProfile profile = resumeDataService.getProfile();
        String targetRole = hasText(request == null ? null : request.targetRole()) ? request.targetRole() : base.title();
        return new ResumeDocumentData(
                choose(profile.name(), base.name()),
                targetRole,
                contactsOf(profile, base.contacts()),
                choose(profile.introduction(), base.summary()),
                skillsOf(base.skills()),
                projectsOf(base.projects()),
                base.work(),
                educationOf(profile, base.education())
        );
    }

    private List<String> contactsOf(PersonalProfile profile, List<String> fallback) {
        List<String> contacts = new ArrayList<>();
        appendIfPresent(contacts, profile.phone());
        appendIfPresent(contacts, profile.email());
        if (contacts.isEmpty()) {
            return fallback;
        }
        return List.copyOf(contacts);
    }

    private List<String> skillsOf(List<String> fallback) {
        List<String> skills = resumeDataService.getSkillGroups().stream()
                .map(SkillGroup::skills)
                .flatMap(List::stream)
                .map(this::formatSkill)
                .toList();
        return skills.isEmpty() ? fallback : skills;
    }

    private List<ProjectItem> projectsOf(List<ProjectItem> fallback) {
        List<ProjectItem> projectItems = resumeDataService.getProjects().stream()
                .map(this::toProjectItem)
                .toList();
        return projectItems.isEmpty() ? fallback : projectItems;
    }

    private ProjectItem toProjectItem(ProjectExperience project) {
        List<String> bullets = new ArrayList<>();
        appendIfPresent(bullets, project.description());
        bullets.addAll(project.responsibilities() == null ? List.of() : project.responsibilities());
        bullets.addAll(project.highlights() == null ? List.of() : project.highlights());
        return new ProjectItem(project.name(), project.role(), project.period(), List.copyOf(bullets));
    }

    private Education educationOf(PersonalProfile profile, Education fallback) {
        String school = choose(profile.school(), fallback.school());
        String major = choose(profile.major(), fallback.major());
        if (hasText(profile.education()) && !major.contains(profile.education())) {
            major = major + " · " + profile.education();
        }
        return new Education(school, major, fallback.period());
    }

    private String formatSkill(SkillItem skill) {
        return skill.name() + "（" + skill.level() + "）";
    }

    private void appendIfPresent(List<String> values, String value) {
        if (hasText(value)) {
            values.add(value);
        }
    }

    private String choose(String candidate, String fallback) {
        return hasText(candidate) ? candidate : fallback;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
