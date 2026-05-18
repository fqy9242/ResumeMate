package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.DashboardData;
import top.codeflux.resumeMate.domain.DashboardStat;
import top.codeflux.resumeMate.domain.QuickAction;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.HistoryRecord;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.SkillCommand;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;
import top.codeflux.resumeMate.domain.ResumeModels.TemplateOption;
import top.codeflux.resumeMate.domain.ResumeModels.WorkItem;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class ResumeDataService {

    private final AtomicReference<PersonalProfile> profile = new AtomicReference<>(
            new PersonalProfile(
                    "李明博",
                    "男",
                    "1996-05-18",
                    "13800000000",
                    "limingbo@example.com",
                    "本科",
                    "上海交通大学",
                    "计算机科学与技术",
                    "高级前端开发工程师",
                    "5年大型互联网公司前端开发经验，专注于高性能 Web 应用构建与前端架构设计。"
            )
    );
    private final CopyOnWriteArrayList<ProjectExperience> projects = new CopyOnWriteArrayList<>(
            List.of(new ProjectExperience(
                    "project-1",
                    "企业级智能客服中台",
                    "核心研发工程师",
                    "2022.08 - 2023.12",
                    List.of("Spring Boot", "Vue 3", "Redis", "NLP"),
                    "面向大型电商平台的智能客服中台系统，旨在通过自然语言处理技术降低人工客服成本，提升工单处理效率。系统支持多渠道接入、意图识别、自动化多轮对话及智能路由分发。",
                    List.of(
                            "主导对话引擎后端的架构设计与核心业务逻辑开发。",
                            "对接第三方NLP服务，优化意图识别缓存策略。",
                            "设计并实现基于WebSocket的客服工作台实时通讯模块。"
                    ),
                    List.of(
                            "系统上线后首月即拦截超过45%的基础咨询问题。",
                            "通过Redis缓存优化，将核心对话接口响应时间从200ms降至50ms以内。",
                            "架构支持日均百万级会话并发，平稳度过双十一大促。"
                    )
            ))
    );
    private final AtomicReference<List<SkillGroup>> skillGroups = new AtomicReference<>(List.of(
            new SkillGroup("前端开发", "code", "4 项技能", List.of(
                    new SkillItem("Vue.js", "精通", 90),
                    new SkillItem("React", "熟练", 75),
                    new SkillItem("Tailwind CSS", "精通", 85)
            )),
            new SkillGroup("后端开发", "server", "2 项技能", List.of(
                    new SkillItem("Node.js", "掌握", 65),
                    new SkillItem("Python", "熟悉", 40)
            )),
            new SkillGroup("数据库", "database", "1 项技能", List.of(
                    new SkillItem("MySQL", "掌握", 70)
            ))
    ));
    private final CopyOnWriteArrayList<HistoryRecord> historyRecords = new CopyOnWriteArrayList<>(List.of(
            new HistoryRecord("history-1", "高级前端工程师_20231025.pdf", "V2.4 • 智能优化版", "高级前端开发 (字节跳动)", 92, "已导出", "2023-10-25 14:30", "document", "blue", null),
            new HistoryRecord("history-2", "全栈工程师_通用版.pdf", "V1.0 • 基础模板", "全栈工程师 (腾讯)", 75, "已导出", "2023-10-24 09:15", "document", "gray", null),
            new HistoryRecord("history-3", "产品经理_跨行尝试.pdf", "V1.1 • 草稿未完成", "高级产品经理 (阿里)", 45, "草稿", "2023-10-20 18:00", "edit-file", "red", null),
            new HistoryRecord("history-4", "Web开发专家_海外岗.pdf", "V3.0 • 英文版", "Senior Web Developer (Google)", 88, "已导出", "2023-10-18 10:45", "document", "blue", null)
    ));

    public DashboardData getDashboard() {
        return new DashboardData(
                List.of(
                        new DashboardStat("简历生成次数", "12", "次", "file-copy", "blue"),
                        new DashboardStat("平均匹配得分", "86", "分", "chart", "cyan"),
                        new DashboardStat("已投递岗位", "5", "个", "send", "orange")
                ),
                List.of(
                        new QuickAction("填写个人信息", "完善基础信息，奠定简历基石", "user", "personal", false),
                        new QuickAction("维护项目经历", "结构化记录核心工作与项目成果", "work", "projects", false),
                        new QuickAction("填写技能信息", "盘点专业技能，建立个人能力标签", "brain", "skills", false),
                        new QuickAction("岗位 JD 分析", "AI 深度解析目标职位核心诉求", "clipboard-search", "jd", false),
                        new QuickAction("智能生成简历", "一键生成定制化、高转化率简历", "sparkle", "generate", true),
                        new QuickAction("岗位匹配分析", "量化评估你的简历与JD的契合度", "radar", "match", false),
                        new QuickAction("简历优化建议", "获取 AI 专家级内容润色与结构建议", "sync", "optimize", false),
                        new QuickAction("简历导出", "支持高清 PDF 格式，随时准备投递", "download", "preview", false)
                )
        );
    }

    public List<ProjectExperience> getProjects() {
        return List.copyOf(projects);
    }

    public ProjectExperience saveProject(ProjectExperience request) {
        ProjectExperience saved = normalizeProject(request);
        deleteProject(saved.id());
        projects.add(saved);
        return saved;
    }

    public ProjectExperience optimizeProject(String id) {
        ProjectExperience current = projects.stream()
                .filter(project -> project.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("项目不存在: " + id));
        ProjectExperience optimized = new ProjectExperience(
                current.id(),
                current.name(),
                current.role(),
                current.period(),
                current.tags(),
                "主导" + current.name() + "后端接口设计与实现，围绕岗位发布、简历投递和匹配分析构建稳定服务能力。",
                merge(current.responsibilities(), "梳理核心业务流程并沉淀可复用接口规范。"),
                merge(current.highlights(), "通过结构化接口设计提升后续功能迭代效率。")
        );
        deleteProject(id);
        projects.add(optimized);
        return optimized;
    }

    public void deleteProject(String id) {
        projects.removeIf(project -> project.id().equals(id));
    }

    private ProjectExperience normalizeProject(ProjectExperience request) {
        String id = choose(request.id(), "project-" + UUID.randomUUID());
        return new ProjectExperience(
                id,
                choose(request.name(), "未命名项目"),
                choose(request.role(), "项目成员"),
                choose(request.period(), "未填写时间"),
                request.tags() == null ? List.of() : request.tags(),
                choose(request.description(), "暂无项目描述。"),
                request.responsibilities() == null ? List.of() : request.responsibilities(),
                request.highlights() == null ? List.of() : request.highlights()
        );
    }

    private List<String> merge(List<String> values, String appended) {
        List<String> result = new ArrayList<>(values == null ? List.of() : values);
        if (!result.contains(appended)) {
            result.add(appended);
        }
        return result;
    }

    public List<SkillGroup> getSkillGroups() {
        return skillGroups.get();
    }

    public List<SkillGroup> saveSkill(SkillCommand command) {
        SkillItem skill = new SkillItem(
                choose(command.name(), "未命名技能"),
                choose(command.level(), levelOf(percentOf(command.percent()))),
                percentOf(command.percent())
        );
        String category = choose(command.category(), "其他");
        List<SkillGroup> updated = new ArrayList<>();
        boolean found = false;
        for (SkillGroup group : skillGroups.get()) {
            if (group.title().equals(category)) {
                List<SkillItem> skills = new ArrayList<>(group.skills());
                skills.removeIf(item -> item.name().equals(skill.name()));
                skills.add(skill);
                updated.add(new SkillGroup(group.title(), group.icon(), skills.size() + " 项技能", List.copyOf(skills)));
                found = true;
            } else {
                updated.add(group);
            }
        }
        if (!found) {
            updated.add(new SkillGroup(category, iconOf(category), "1 项技能", List.of(skill)));
        }
        skillGroups.set(List.copyOf(updated));
        return getSkillGroups();
    }

    public List<SkillItem> extractSkills(String targetRole) {
        if (targetRole != null && targetRole.contains("后端")) {
            return List.of(
                    new SkillItem("Spring Boot", "熟练", 82),
                    new SkillItem("MyBatis-Plus", "掌握", 76),
                    new SkillItem("Redis", "掌握", 72)
            );
        }
        return List.of(
                new SkillItem("TypeScript", "熟练", 80),
                new SkillItem("Next.js", "掌握", 72),
                new SkillItem("前端工程化", "熟练", 78)
        );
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
        return percent == null || percent <= 0 ? 60 : percent;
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

    public List<TemplateOption> getTemplates() {
        return List.of(
                new TemplateOption("简洁模板", "排版清晰，重点突出，适用于大多数传统行业与日常求职。", "document", true),
                new TemplateOption("技术岗模板", "弱化花哨设计，强化专业技能栈与开源项目展示，紧凑度高。", "code", false),
                new TemplateOption("应届生模板", "侧重校园经历、获奖情况与学术研究，弥补工作经验不足。", "school", false)
        );
    }

    public ResumeDocumentData getGeneratedResume() {
        return new ResumeDocumentData(
                "李明博",
                "高级前端开发工程师",
                List.of("+86 138-0000-0000", "limingbo@example.com", "上海市, 浦东新区", "github.com/limingbo"),
                "5年大型互联网公司前端开发经验，专注于高性能 Web 应用构建与前端架构设计。熟练掌握 React 生态及底层原理，主导过多个千万级日活业务的核心模块开发，显著提升页面首屏加载速度及交互流畅度。具备优秀的跨部门沟通协调能力与团队技术攻坚经验。",
                List.of("React / Next.js", "TypeScript", "Vue 3 生态", "前端性能优化 (精通)", "Node.js (BFF层)", "Webpack / Vite", "微前端架构"),
                List.of(
                        new ProjectItem(
                                "企业级智能中后台系统构建",
                                "前端架构师 / 核心开发",
                                "2022.05 - 至今",
                                List.of(
                                        "基于 React + TypeScript + Vite 从零搭建大型微前端架构体系，接入十余个子业务系统。",
                                        "设计并实现了一套高可用的通用组件库，提升全团队开发效率约 40%。",
                                        "主导性能优化专项，通过路由懒加载、Tree-shaking及服务端渲染(SSR)改造，将核心页面首屏时间降低至 800ms 内。"
                                )
                        ),
                        new ProjectItem(
                                "高并发电商大促活动场馆",
                                "高级前端开发",
                                "2020.10 - 2022.04",
                                List.of("负责双十一、618等S级大促活动主会场的前端开发与稳定性保障。", "实现复杂动效的流畅降级方案，保障在低端机型上的可用性。")
                        )
                ),
                List.of(),
                new Education("上海交通大学", "计算机科学与技术 · 本科", "2014.09 - 2018.06")
        );
    }

    public ResumeDocumentData getPreviewResume() {
        return new ResumeDocumentData(
                "林晓明",
                "高级产品经理 / AI应用方向",
                List.of("linxiaoming@example.com", "+86 138 0000 0000", "北京市朝阳区", "github.com/linxm"),
                "拥有6年互联网产品经验，深耕AI工具与SaaS平台领域。具备卓越的产品架构能力与业务闭环思维，曾主导两款千万级用户产品的从0到1孵化。精通大语言模型（LLM）应用场景落地，擅长通过数据驱动优化用户体验。在跨团队协同与项目推进方面表现出色，致力于将前沿技术转化为实际商业价值。",
                List.of("产品架构设计", "LLM应用落地", "数据分析 (SQL/Python)", "Axure / Figma", "敏捷开发管理", "商业化策略"),
                List.of(),
                List.of(
                        new WorkItem("北京星火智创科技有限公司", "2021.05 - 至今", "高级产品经理 - AI应用部", List.of(
                                "负责公司核心AI写作助手产品的全生命周期管理，带领15人跨职能团队完成产品迭代。",
                                "设计并落地基于LLM的智能文档生成引擎，使内容生成效率提升300%，用户留存率提高25%。",
                                "建立完善的数据指标体系，通过A/B测试优化核心转化漏斗，实现付费转化率环比增长15%。"
                        )),
                        new WorkItem("云端视界网络科技有限公司", "2018.07 - 2021.04", "产品经理 - SaaS平台", List.of(
                                "主导企业级SaaS协作平台的架构梳理与重构，完成模块化改造。",
                                "深入调研B端客户需求，输出产品PRD和原型，推动研发按期交付。"
                        ))
                ),
                new Education("北京邮电大学", "计算机科学与技术 / 本科", "2014.09 - 2018.06")
        );
    }

    public List<HistoryRecord> getHistoryRecords() {
        return List.copyOf(historyRecords);
    }

    public HistoryRecord saveHistoryRecord(HistoryRecord request) {
        HistoryRecord saved = new HistoryRecord(
                choose(request.id(), "history-" + UUID.randomUUID()),
                choose(request.name(), "未命名简历.pdf"),
                choose(request.version(), "V1.0 • 保存版本"),
                choose(request.target(), "通用岗位"),
                request.score(),
                choose(request.status(), "已保存"),
                choose(request.time(), "刚刚"),
                choose(request.icon(), "document"),
                choose(request.tone(), "blue"),
                request.resume()
        );
        deleteHistoryRecord(saved.id());
        historyRecords.add(0, saved);
        return saved;
    }

    public void deleteHistoryRecord(String id) {
        historyRecords.removeIf(record -> record.id().equals(id));
    }

    public PersonalProfile getProfile() {
        return profile.get();
    }

    public PersonalProfile saveProfile(PersonalProfile request) {
        PersonalProfile current = profile.get();
        PersonalProfile saved = new PersonalProfile(
                choose(request.name(), current.name()),
                choose(request.gender(), current.gender()),
                choose(request.birthDate(), current.birthDate()),
                choose(request.phone(), current.phone()),
                choose(request.email(), current.email()),
                choose(request.education(), current.education()),
                choose(request.school(), current.school()),
                choose(request.major(), current.major()),
                choose(request.targetRole(), current.targetRole()),
                choose(request.introduction(), current.introduction())
        );
        profile.set(saved);
        return saved;
    }

    private String choose(String candidate, String fallback) {
        return candidate == null || candidate.isBlank() ? fallback : candidate;
    }
}
