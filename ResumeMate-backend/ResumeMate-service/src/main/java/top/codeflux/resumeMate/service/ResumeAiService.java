package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.AiModels.AdviceStep;
import top.codeflux.resumeMate.domain.AiModels.GenerateResumeRequest;
import top.codeflux.resumeMate.domain.AiModels.HelpAssistantAnswer;
import top.codeflux.resumeMate.domain.AiModels.HelpAssistantRequest;
import top.codeflux.resumeMate.domain.AiModels.JdHardRequirement;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysis;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysisRequest;
import top.codeflux.resumeMate.domain.AiModels.JdSkill;
import top.codeflux.resumeMate.domain.AiModels.JdTechnologyCluster;
import top.codeflux.resumeMate.domain.AiModels.MatchAnalysisRequest;
import top.codeflux.resumeMate.domain.AiModels.MatchReport;
import top.codeflux.resumeMate.domain.AiModels.MatchMetric;
import top.codeflux.resumeMate.domain.AiModels.OptimizationRequest;
import top.codeflux.resumeMate.domain.AiModels.OptimizeSuggestion;
import top.codeflux.resumeMate.domain.AiModels.ProfileDiagnosis;
import top.codeflux.resumeMate.domain.AiModels.ProfileDiagnosisRequest;
import top.codeflux.resumeMate.domain.AiModels.ProfileIntroduction;
import top.codeflux.resumeMate.domain.AiModels.ProfileIntroductionRequest;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationAnswer;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationGuidance;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationGuidanceRequest;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationQuestion;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationResult;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.EducationExperience;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJob;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJobResult;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;
import top.codeflux.resumeMate.domain.ResumeModels.WorkItem;
import top.codeflux.resumeMate.persistence.CurrentUserContext;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

@Service
public class ResumeAiService {

    private static final Logger log = LoggerFactory.getLogger(ResumeAiService.class);

    private static final List<String> KEYWORD_CANDIDATES = List.of(
            "Java", "Spring Boot", "Spring Cloud", "Spring MVC", "Spring Security", "MyBatis", "MyBatis-Plus",
            "Redis", "MySQL", "PostgreSQL", "MongoDB", "RabbitMQ", "Kafka", "RocketMQ", "Elasticsearch",
            "Docker", "Kubernetes", "Linux", "Vue", "Vue 3", "React", "TypeScript", "JavaScript", "Node.js",
            "Next.js", "Vite", "Webpack", "性能优化", "工程化", "微前端", "前端架构", "后端开发", "接口设计",
            "系统设计", "高并发", "分布式", "消息队列", "缓存", "服务治理", "数据分析", "Python", "机器学习",
            "大模型", "AI"
    );
    private static final List<String> SKILL_CANDIDATES = List.of(
            "Java", "Spring Boot", "Spring Cloud", "Spring MVC", "Spring Security", "MyBatis", "MyBatis-Plus", "Redis", "MySQL",
            "PostgreSQL", "MongoDB", "RabbitMQ", "Kafka", "RocketMQ", "Elasticsearch", "Docker", "Kubernetes", "Linux",
            "Vue.js", "Vue 3", "React", "TypeScript", "JavaScript", "Node.js", "Next.js", "Vite",
            "Webpack", "Python", "Django", "Flask", "FastAPI", "C++", "Go", "机器学习", "深度学习",
            "大模型", "NLP", "数据分析", "SQL", "微服务", "高并发", "系统设计", "性能优化"
    );
    private static final int DEFAULT_JOB_PAGE_SIZE = 20;
    private static final int MAX_JOB_PAGE_SIZE = 20;
    private static final int MAX_JOB_SEARCH_LIMIT = 100;
    private static final TypeReference<RelatedJobResult> RELATED_JOB_RESULT_TYPE = new TypeReference<>() {
    };

    private final ResumeDataService resumeDataService;
    private final PromptTemplateService promptTemplateService;
    private final BossJobCrawlerService bossJobCrawlerService;
    private final ResumeRagService resumeRagService;
    private final ResumeRagPromptService resumeRagPromptService;
    private final RedisSupportService redisSupportService;
    private final PointService pointService;
    private final Duration relatedJobsCacheTtl;
    private final ObjectMapper objectMapper;
    private final ChatClient chatClient;
    private final String openAiApiKey;
    private final String openAiModel;
    private final int openAiMaxTokens;
    private final int aiRequestTimeoutSeconds;
    private final int resumeGenerationTimeoutSeconds;
    private final boolean jsonResponseFormatEnabled;

    private record JobSearchAggregation(
            List<RelatedJob> jobs,
            String source,
            String keywordLabel,
            String searchUrl,
            String message
    ) {
    }

    private record JobKeywordPlan(List<String> keywords, String source) {
    }

    public ResumeAiService(
            ResumeDataService resumeDataService,
            PromptTemplateService promptTemplateService,
            BossJobCrawlerService bossJobCrawlerService,
            ResumeRagService resumeRagService,
            ResumeRagPromptService resumeRagPromptService,
            RedisSupportService redisSupportService,
            PointService pointService,
            ChatClient.Builder chatClientBuilder,
            @Value("${spring.ai.openai.api-key:}") String openAiApiKey,
            @Value("${spring.ai.openai.chat.options.model:gpt-4o-mini}") String openAiModel,
            @Value("${spring.ai.openai.chat.options.max-tokens:8000}") int openAiMaxTokens,
            @Value("${resumemate.ai.request-timeout-seconds:300}") int aiRequestTimeoutSeconds,
            @Value("${resumemate.ai.resume-generation-timeout-seconds:900}") int resumeGenerationTimeoutSeconds,
            @Value("${resumemate.ai.json-response-format-enabled:true}") boolean jsonResponseFormatEnabled,
            @Value("${resumemate.redis.related-jobs-ttl-seconds:600}") long relatedJobsTtlSeconds
    ) {
        this.resumeDataService = resumeDataService;
        this.promptTemplateService = promptTemplateService;
        this.bossJobCrawlerService = bossJobCrawlerService;
        this.resumeRagService = resumeRagService;
        this.resumeRagPromptService = resumeRagPromptService;
        this.redisSupportService = redisSupportService;
        this.pointService = pointService;
        this.relatedJobsCacheTtl = Duration.ofSeconds(Math.max(1, relatedJobsTtlSeconds));
        this.objectMapper = new ObjectMapper();
        this.chatClient = chatClientBuilder.build();
        this.openAiApiKey = openAiApiKey;
        this.openAiModel = openAiModel;
        this.openAiMaxTokens = Math.max(512, openAiMaxTokens);
        this.aiRequestTimeoutSeconds = Math.max(60, aiRequestTimeoutSeconds);
        this.resumeGenerationTimeoutSeconds = Math.max(60, resumeGenerationTimeoutSeconds);
        this.jsonResponseFormatEnabled = jsonResponseFormatEnabled;
    }

    public HelpAssistantAnswer answerHelpQuestion(HelpAssistantRequest request) {
        String question = clean(request == null ? "" : request.question());
        if (question.isBlank()) {
            return new HelpAssistantAnswer(
                    "本地规则返回",
                    "请先输入你想了解的问题，例如“上传简历分享会泄露手机号吗？”。",
                    List.of(),
                    false
            );
        }
        spendPoints("HELP_ASSISTANT", "AI 帮助中心问答");
        ResumeRagPromptService.RenderedRagPrompt ragPrompt = resumeRagPromptService.render(
                "help-assistant-user.txt",
                Map.of("question", question),
                "ResumeMate 帮助中心\n" + question,
                5,
                5000
        );
        if (hasText(openAiApiKey)) {
            try {
                return answerHelpQuestionWithAi(ragPrompt, question);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                String ragContext = resumeRagService.retrieveContext(question, 5);
                List<String> references = ragReferences(ragContext);
                return localHelpAnswer(question, ragContext, references, "AI暂时不可用，已根据系统资料回答。");
            }
        }
        String ragContext = resumeRagService.retrieveContext(question, 5);
        List<String> references = ragReferences(ragContext);
        return localHelpAnswer(question, ragContext, references, "AI暂时不可用，已根据系统资料回答。");
    }

    public JdAnalysis analyzeJd(JdAnalysisRequest request) {
        String rawText = request == null ? "" : clean(request.rawDescription());
        if (rawText.isBlank()) {
            return emptyJdAnalysis();
        }
        spendPoints("JD_ANALYSIS", "岗位 JD 分析");
        resumeRagService.rememberJobDescription(
                request == null ? "" : request.title(),
                request == null ? "" : request.company(),
                rawText
        );
        if (hasText(openAiApiKey)) {
            try {
                return analyzeJdWithAi(request);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                return localJdAnalysis(request, "AI调用失败：" + safeErrorMessage(error) + "。已使用本地规则分析。");
            }
        }
        return localJdAnalysis(request, "未配置BIGO_AI_KEY，当前为本地规则分析。");
    }

    public MatchReport analyzeMatch(MatchAnalysisRequest request) {
        String jdText = clean(request == null ? "" : request.jdText());
        String resumeDocumentId = clean(request == null ? "" : request.resumeDocumentId());
        if (resumeDocumentId.isBlank()) {
            return emptyMatchReport(
                    "未选择简历",
                    "请先选择一份已保存简历，系统会基于该简历与目标JD计算岗位匹配度。",
                    new AdviceStep("选择分析简历", "进入岗位匹配分析后，先从“我的简历”归档中选择本次要投递的简历。")
            );
        }
        ResumeArchive archive = resumeDataService.getResumeArchive(resumeDocumentId);
        ResumeDocumentData resume = archive.resume();
        String targetRole = choose(request == null ? "" : request.targetRole(), choose(archive.position(), resume == null ? "" : resume.title()));
        if (jdText.isBlank()) {
            return emptyMatchReport(
                    "未提供JD",
                    "已选择简历《" + choose(archive.name(), targetRole) + "》，请继续粘贴目标岗位JD后再开始分析。",
                    new AdviceStep("补充目标JD", "粘贴岗位职责和任职要求后，匹配结果会基于所选简历重新计算。")
            );
        }
        spendPoints("MATCH_ANALYSIS", "岗位匹配分析");
        resumeRagService.rememberJobDescription(targetRole, "", jdText);

        List<String> jdKeywords = extractKeywords(jdText + " " + targetRole);
        String resumeText = reviewTextOf(archive);
        String skillsText = resume == null ? "" : String.join(" ", safeList(resume.skills()));
        String projectsText = resume == null ? "" : safeList(resume.projects()).stream()
                .map(project -> project.name() + " " + project.role() + " " + String.join(" ", safeList(project.bullets())))
                .reduce("", (left, right) -> left + " " + right);

        int skillScore = coverage(jdKeywords, skillsText);
        int projectScore = coverage(jdKeywords, projectsText);
        int keywordScore = coverage(jdKeywords, resumeText);
        int totalScore = jdKeywords.isEmpty() ? 0 : Math.round((skillScore + projectScore + keywordScore) / 3.0f);
        List<String> missingSkills = jdKeywords.stream()
                .filter(keyword -> !containsIgnoreCase(resumeText, keyword))
                .toList();

        List<AdviceStep> adviceSteps = new ArrayList<>();
        if (!missingSkills.isEmpty()) {
            adviceSteps.add(new AdviceStep("补齐JD关键词", "当前简历未覆盖：" + String.join("、", missingSkills) + "。请只补充你真实具备的经历和技能。"));
        }
        if (resume == null || safeList(resume.projects()).isEmpty()) {
            adviceSteps.add(new AdviceStep("补充项目经历", "当前未维护项目经历，匹配计算缺少项目贡献和成果依据。"));
        }
        if (resume == null || safeList(resume.skills()).isEmpty()) {
            adviceSteps.add(new AdviceStep("补充技能信息", "当前未维护技能信息，技能匹配度只能按 0 分计算。"));
        }
        MatchReport baseline = new MatchReport(
                totalScore,
                "本地匹配基线",
                List.of(
                        new MatchMetric("技能匹配度", skillScore, "code", "cyan"),
                        new MatchMetric("项目匹配度", projectScore, "folder", "blue"),
                        new MatchMetric("关键词覆盖率", keywordScore, "file-search", "orange")
                ),
                missingSkills,
                "已根据真实JD关键词与所选简历《" + choose(archive.name(), targetRole) + "》计算本地匹配基线。",
                List.copyOf(adviceSteps)
        );
        if (!hasText(openAiApiKey)) {
            return baseline;
        }
        try {
            return analyzeMatchWithAi(
                    archive,
                    targetRole,
                    jdText,
                    resumeText,
                    skillScore,
                    projectScore,
                    keywordScore,
                    missingSkills,
                    adviceSteps
            );
        } catch (RuntimeException | IOException | InterruptedException error) {
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Spring AI match analysis failed; using deterministic baseline: {}", safeErrorMessage(error));
            return new MatchReport(
                    baseline.totalScore(),
                    "本地匹配基线",
                    baseline.metrics(),
                    baseline.missingSkills(),
                    baseline.diagnosis() + " AI 综合分析暂时不可用，当前结果未使用模型推断。",
                    baseline.adviceSteps()
            );
        }
    }

    private MatchReport emptyMatchReport(String percentile, String diagnosis, AdviceStep adviceStep) {
        return new MatchReport(
                0,
                percentile,
                List.of(
                        new MatchMetric("技能匹配度", 0, "code", "cyan"),
                        new MatchMetric("项目匹配度", 0, "folder", "blue"),
                        new MatchMetric("关键词覆盖率", 0, "file-search", "orange")
                ),
                List.of(),
                diagnosis,
                List.of(adviceStep)
        );
    }

    private MatchReport analyzeMatchWithAi(
            ResumeArchive archive,
            String targetRole,
            String jdText,
            String resumeText,
            int baselineSkillScore,
            int baselineProjectScore,
            int baselineKeywordScore,
            List<String> baselineMissingSkills,
            List<AdviceStep> baselineAdvice
    ) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("match-analysis-system.txt");
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "match-analysis-user.txt",
                Map.of(
                        "targetRole", safe(targetRole),
                        "resumeName", safe(archive.name()),
                        "jdText", compactForPrompt(jdText, 9000),
                        "resumeText", compactForPrompt(resumeText, 9000),
                        "baselineSkillScore", String.valueOf(baselineSkillScore),
                        "baselineProjectScore", String.valueOf(baselineProjectScore),
                        "baselineKeywordScore", String.valueOf(baselineKeywordScore),
                        "baselineMissingSkills", String.join("、", safeList(baselineMissingSkills))
                ),
                "岗位匹配分析\n" + safe(targetRole) + "\n" + jdText + "\n" + resumeText,
                4,
                5000
        );
        JsonNode root = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        int skillScore = scoreOrDefault(root.path("skillScore"), baselineSkillScore);
        int projectScore = scoreOrDefault(root.path("projectScore"), baselineProjectScore);
        int keywordScore = scoreOrDefault(root.path("keywordScore"), baselineKeywordScore);
        int totalScore = Math.round((skillScore + projectScore + keywordScore) / 3.0f);
        List<String> missingSkills = textList(root.path("missingSkills"), 12);
        if (missingSkills.isEmpty()) {
            missingSkills = List.copyOf(safeList(baselineMissingSkills));
        }
        List<AdviceStep> adviceSteps = matchAdviceSteps(root.path("adviceSteps"), 6);
        if (adviceSteps.isEmpty()) {
            adviceSteps = List.copyOf(safeList(baselineAdvice));
        }
        return new MatchReport(
                totalScore,
                choose(root.path("matchLevel").asText(), matchLevel(totalScore)),
                List.of(
                        new MatchMetric("技能匹配度", skillScore, "code", "cyan"),
                        new MatchMetric("项目匹配度", projectScore, "folder", "blue"),
                        new MatchMetric("关键词覆盖率", keywordScore, "file-search", "orange")
                ),
                missingSkills,
                choose(root.path("diagnosis").asText(), "AI 已结合岗位语义、简历证据和知识库参考完成综合匹配分析。"),
                adviceSteps
        );
    }

    private int scoreOrDefault(JsonNode node, int fallback) {
        return node != null && node.canConvertToInt() ? clamp(node.asInt(), 0, 100) : clamp(fallback, 0, 100);
    }

    private List<AdviceStep> matchAdviceSteps(JsonNode node, int limit) {
        if (node == null || !node.isArray()) {
            return List.of();
        }
        List<AdviceStep> values = new ArrayList<>();
        for (JsonNode item : node) {
            String title = compact(item.path("title").asText());
            String detail = compact(item.path("detail").asText());
            if (hasText(title) && hasText(detail)) {
                values.add(new AdviceStep(title, detail));
            }
            if (values.size() >= Math.max(1, limit)) {
                break;
            }
        }
        return List.copyOf(values);
    }

    private String matchLevel(int score) {
        if (score >= 85) {
            return "AI + RAG 评估：高度匹配";
        }
        if (score >= 70) {
            return "AI + RAG 评估：较为匹配";
        }
        if (score >= 55) {
            return "AI + RAG 评估：部分匹配";
        }
        return "AI + RAG 评估：差距较大";
    }

    public List<OptimizeSuggestion> optimizeResume(OptimizationRequest request) {
        String targetRole = clean(request == null ? "" : request.targetRole());
        String resumeId = clean(request == null ? "" : request.resumeDocumentId());
        String jdText = clean(request == null ? "" : request.jdText());
        ResumeDocumentData resume;
        String resumeText;
        if (hasText(resumeId)) {
            ResumeArchive archive = resumeDataService.getResumeArchive(resumeId);
            resume = archive.resume();
            resumeText = reviewTextOf(archive);
            targetRole = choose(targetRole, archive.position());
        } else {
            resume = request != null && request.currentResume() != null
                    ? request.currentResume() : resumeDataService.getPreviewResume();
            resumeText = resumeText(resume);
            if (!hasText(resumeText)) {
                resume = resumeDataService.getGeneratedResume();
                resumeText = resumeText(resume);
            }
        }
        String resolvedRole = choose(targetRole, resume == null ? "" : resume.title());
        if (hasText(resumeText)) {
            spendPoints("RESUME_OPTIMIZATION", "简历优化建议");
            if (hasText(jdText)) resumeRagService.rememberJobDescription(resolvedRole, "", jdText);
        }
        if (hasText(openAiApiKey) && hasText(resumeText)) {
            try {
                return optimizeResumeWithAi(resolvedRole, resumeText, resume, jdText);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                return localOptimizeSuggestions(resume, resolvedRole, "AI暂时不可用，已根据当前简历生成建议。");
            }
        }
        return localOptimizeSuggestions(resume, resolvedRole, "未配置AI密钥，已根据当前简历生成建议。");
    }

    public List<SkillItem> extractSkills(String targetRole) {
        ResumeDocumentData resume = resumeDataService.buildResumeFromCurrentData(clean(targetRole));
        String resumeText = resumeText(resume);
        if (!hasText(resumeText)) {
            return List.of();
        }
        spendPoints("SKILL_EXTRACTION", "专业技能提取");
        if (hasText(openAiApiKey)) {
            try {
                return extractSkillsWithAi(targetRole, resumeText);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        return localExtractedSkills(resumeText);
    }

    public ProjectExperience optimizeProject(String projectId) {
        String id = clean(projectId);
        ProjectExperience project = resumeDataService.getProjects().stream()
                .filter(item -> id.equals(clean(item.id())))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("项目不存在: " + id));
        spendPoints("PROJECT_OPTIMIZATION", "项目经历优化");
        if (hasText(openAiApiKey)) {
            try {
                return optimizeProjectWithAi(project);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        return localOptimizeProject(project);
    }

    private List<OptimizeSuggestion> optimizeResumeWithAi(
            String targetRole, String resumeText, ResumeDocumentData resume, String jdText
    ) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("resume-optimization-system.txt");
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "resume-optimization-user.txt",
                Map.of(
                        "targetRole", safe(targetRole),
                        "resumeText", compactForPrompt(resumeText, 9000),
                        "resumeStructure", compactForPrompt(objectMapper.writeValueAsString(resume), 12000),
                        "jdText", compactForPrompt(choose(jdText, "未提供具体 JD，请仅围绕目标岗位和已有事实优化。"), 9000)
                ),
                "简历优化\n" + safe(targetRole) + "\n" + jdText + "\n" + resumeText
        );
        JsonNode root = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        List<OptimizeSuggestion> suggestions = new ArrayList<>();
        root.path("suggestions").forEach(item -> {
            String tag = choose(item.path("tag").asText(), "简历表达");
            String optimized = clean(item.path("optimized").asText());
            if (hasText(optimized)) {
                suggestions.add(new OptimizeSuggestion(
                        tag,
                        choose(item.path("icon").asText(), "sparkle"),
                        choose(item.path("tone").asText(), "blue"),
                        compactForAnswer(item.path("desc").asText(), 180),
                        clean(item.path("original").asText()),
                        optimized
                ));
            }
        });
        if (suggestions.isEmpty()) {
            throw new IOException("OpenAI response has no usable optimization suggestions");
        }
        return List.copyOf(suggestions.stream().limit(6).toList());
    }

    private List<OptimizeSuggestion> localOptimizeSuggestions(ResumeDocumentData resume, String targetRole, String source) {
        ResumeDocumentData value = resume == null
                ? new ResumeDocumentData("", targetRole, List.of(), "", List.of(), List.of(), List.of(), null, List.of(), "", "")
                : resume;
        String summary = clean(value.summary());
        List<OptimizeSuggestion> suggestions = new ArrayList<>();
        if (summary.length() < 40) {
            suggestions.add(new OptimizeSuggestion(
                    "完善个人简介",
                    "edit-note",
                    "blue",
                    "个人简介较短，尚未形成与目标岗位对应的能力概括。",
                    choose(summary, "暂无个人简介"),
                    "围绕" + choose(targetRole, "目标岗位") + "补充技术栈、核心职责和可验证成果。"
            ));
        }
        List<ProjectItem> projects = safeList(value.projects());
        if (projects.isEmpty()) {
            suggestions.add(new OptimizeSuggestion(
                    "补充项目经历",
                    "work",
                    "orange",
                    "当前简历没有可用于证明能力的项目经历。",
                    "暂无项目经历",
                    "补充一个真实项目，并写清项目背景、个人职责、技术方案和结果。"
            ));
        } else if (projects.stream().noneMatch(project -> containsAny(String.join(" ", safeList(project.bullets())), List.of("%", "提升", "降低", "减少", "增加", "并发", "毫秒")))) {
            suggestions.add(new OptimizeSuggestion(
                    "补充量化成果",
                    "chart",
                    "cyan",
                    "项目描述缺少结果数据，招聘方难以判断实际贡献。",
                    "项目描述中暂未发现明显量化结果",
                    "在真实项目中补充性能、效率、规模、转化率或成本变化等结果数据。"
            ));
        }
        if (safeList(value.skills()).isEmpty()) {
            suggestions.add(new OptimizeSuggestion(
                    "补充技术关键词",
                    "code",
                    "purple",
                    "技能区为空，岗位检索和匹配分析缺少明确依据。",
                    "暂无技能关键词",
                    "补充与" + choose(targetRole, "目标岗位") + "相关且真实掌握的技术、工具和业务关键词。"
            ));
        }
        if (suggestions.isEmpty()) {
            suggestions.add(new OptimizeSuggestion(
                    "岗位适配",
                    "check",
                    "blue",
                    "当前简历基础信息较完整，可以继续针对目标岗位微调。",
                    "基础结构已具备",
                    "将目标岗位最相关的技能和项目成果放在简历前半部分，并删减无关内容。"
            ));
        }
        return List.copyOf(suggestions.stream().limit(6).map(item -> new OptimizeSuggestion(
                item.tag(), item.icon(), item.tone(), clean(source) + " " + item.desc(),
                item.original(), item.optimized(), false
        )).toList());
    }

    private List<SkillItem> extractSkillsWithAi(String targetRole, String resumeText) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("skill-extraction-system.txt");
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "skill-extraction-user.txt",
                Map.of(
                        "targetRole", safe(targetRole),
                        "resumeText", compactForPrompt(resumeText, 8000)
                ),
                "专业技能提取\n" + safe(targetRole) + "\n" + resumeText
        );
        JsonNode root = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        List<SkillItem> skills = new ArrayList<>();
        root.path("skills").forEach(item -> {
            String name = clean(item.path("name").asText());
            if (!hasText(name)) {
                return;
            }
            int percent = item.path("percent").canConvertToInt() ? item.path("percent").asInt() : 60;
            skills.add(new SkillItem(name, choose(item.path("level").asText(), skillLevelOf(percent)), clamp(percent, 0, 100)));
        });
        if (skills.isEmpty()) {
            throw new IOException("OpenAI response has no usable skills");
        }
        return List.copyOf(skills.stream().limit(12).toList());
    }

    private ProjectExperience optimizeProjectWithAi(ProjectExperience project) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("project-optimization-system.txt");
        String projectText = safe(project.name()) + "\n" + safe(project.role()) + "\n"
                + String.join(" ", safeList(project.tags())) + "\n" + safe(project.description()) + "\n"
                + String.join(" ", safeList(project.responsibilities())) + "\n"
                + String.join(" ", safeList(project.highlights()));
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "project-optimization-user.txt",
                Map.of(
                        "name", safe(project.name()),
                        "role", safe(project.role()),
                        "period", safe(project.period()),
                        "tags", String.join("、", safeList(project.tags())),
                        "description", safe(project.description()),
                        "responsibilities", String.join("；", safeList(project.responsibilities())),
                        "highlights", String.join("；", safeList(project.highlights()))
                ),
                "项目经历优化\n" + projectText
        );
        JsonNode root = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        String description = choose(root.path("description").asText(), project.description());
        List<String> responsibilities = textList(root.path("responsibilities"), 6);
        List<String> highlights = textList(root.path("highlights"), 6);
        if (responsibilities.isEmpty()) {
            responsibilities = safeList(project.responsibilities());
        }
        if (highlights.isEmpty()) {
            highlights = safeList(project.highlights());
        }
        return new ProjectExperience(
                project.id(),
                project.name(),
                project.role(),
                project.period(),
                safeList(project.tags()),
                description,
                responsibilities,
                highlights
        );
    }

    private ProjectExperience localOptimizeProject(ProjectExperience project) {
        List<String> responsibilities = new ArrayList<>(safeList(project.responsibilities()));
        List<String> highlights = new ArrayList<>(safeList(project.highlights()));
        if (responsibilities.isEmpty()) {
            responsibilities.add("补充本人负责的具体模块、技术方案和协作边界。");
        }
        if (highlights.isEmpty()) {
            highlights.add("补充真实的性能、效率、规模或业务结果。");
        }
        String description = clean(project.description());
        if (!hasText(description)) {
            description = "请根据项目背景、目标和实际业务价值补充项目描述。";
        }
        return new ProjectExperience(
                project.id(),
                project.name(),
                project.role(),
                project.period(),
                safeList(project.tags()),
                description,
                List.copyOf(responsibilities),
                List.copyOf(highlights)
        );
    }

    private List<SkillItem> localExtractedSkills(String resumeText) {
        List<SkillItem> skills = new ArrayList<>();
        for (String candidate : SKILL_CANDIDATES) {
            if (containsIgnoreCase(resumeText, candidate)) {
                skills.add(new SkillItem(candidate, "熟悉", 60));
            }
        }
        return List.copyOf(skills.stream().limit(12).toList());
    }

    private String skillLevelOf(int percent) {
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

    public ResumeReview reviewResume(String resumeDocumentId) {
        String id = clean(resumeDocumentId);
        if (id.isBlank()) {
            return reviewResume(id, true);
        }
        ResumeArchive archive = resumeDataService.getResumeArchive(id);
        if (isCompletedReview(archive.review())) {
            return archive.review();
        }
        String source = archive.review() == null ? "" : clean(archive.review().source());
        if ("评分处理中".equals(source)) {
            return archive.review();
        }
        if ("评分排队中".equals(source)) {
            String userId = CurrentUserContext.requiredUserId();
            if (!resumeDataService.claimResumeReview(id, userId)) {
                return resumeDataService.getResumeArchive(id).review();
            }
            return reviewResume(id, false);
        }
        return reviewResume(id, true);
    }

    ResumeReview reviewResumeInBackground(String resumeDocumentId) {
        ResumeReview existing = resumeDataService.getResumeArchive(resumeDocumentId).review();
        if (isCompletedReview(existing)) return existing;
        return reviewResume(resumeDocumentId, false);
    }

    private ResumeReview reviewResume(String resumeDocumentId, boolean chargePoints) {
        String id = clean(resumeDocumentId);
        if (id.isBlank()) {
            return new ResumeReview(
                    "本地规则返回",
                    0,
                    "请先选择一份简历再进行评分。",
                    List.of(),
                    List.of("进入“我的简历”选择已保存或已上传的简历后再评分。"),
                    List.of("缺少可分析的简历内容。")
            );
        }
        ResumeArchive archive = resumeDataService.getResumeArchive(id);
        String resumeText = reviewTextOf(archive);
        if (chargePoints) {
            spendPoints("RESUME_REVIEW", "简历 AI 评分");
        }
        ResumeReview review;
        if (hasText(openAiApiKey) && hasText(resumeText)) {
            try {
                review = reviewResumeWithAi(archive, resumeText);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                review = localResumeReview(resumeText, "已根据当前简历内容完成评分。");
            }
        } else if (!hasText(resumeText)) {
            review = localResumeReview(resumeText, "未能提取到可分析文本，请上传可复制文本的 PDF、DOCX 或 TXT 简历。");
        } else {
            review = localResumeReview(resumeText, "已根据当前简历内容完成评分。");
        }
        return resumeDataService.saveResumeReview(id, review).review();
    }

    private boolean isCompletedReview(ResumeReview review) {
        if (review == null || review.score() < 0 || clean(review.source()).isBlank()) {
            return false;
        }
        String source = clean(review.source());
        return !"评分排队中".equals(source)
                && !"评分处理中".equals(source)
                && !"异步评分失败".equals(source);
    }

    public RelatedJobResult findRelatedJobs(String resumeDocumentId) {
        return findRelatedJobs(resumeDocumentId, 1, DEFAULT_JOB_PAGE_SIZE);
    }

    public RelatedJobResult findRelatedJobs(String resumeDocumentId, int page, int size) {
        int resolvedPage = Math.max(1, page);
        int resolvedSize = Math.max(1, Math.min(size, MAX_JOB_PAGE_SIZE));
        int searchLimit = Math.min(resolvedPage * resolvedSize, MAX_JOB_SEARCH_LIMIT);
        String id = clean(resumeDocumentId);
        if (id.isBlank()) {
            RelatedJobResult result = paginateRelatedJobs(
                    bossJobCrawlerService.findRelatedJobs("", searchLimit),
                    resolvedPage,
                    resolvedSize
            );
            resumeRagService.rememberRelatedJobs(result);
            return result;
        }
        ResumeArchive archive = resumeDataService.getResumeArchive(id);
        String cacheKey = relatedJobsCacheKey(archive, resolvedPage, resolvedSize);
        var cached = redisSupportService.getJson(cacheKey, RELATED_JOB_RESULT_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        spendPoints("RELATED_JOBS", "相关岗位搜索与推荐");
        String resumeText = reviewTextOf(archive);
        JobKeywordPlan keywordPlan = recommendJobKeywords(archive, resumeText);
        JobSearchAggregation aggregation = searchJobsByKeywords(keywordPlan, searchLimit);
        List<RelatedJob> pageJobs = pageItems(aggregation.jobs(), resolvedPage, resolvedSize);
        RelatedJobResult result = new RelatedJobResult(
                aggregation.source(),
                aggregation.keywordLabel(),
                aggregation.searchUrl(),
                pagedJobMessage(aggregation.message(), resolvedPage, resolvedSize, pageJobs),
                pageJobs
        );
        redisSupportService.setJson(cacheKey, result, relatedJobsCacheTtl);
        resumeRagService.rememberRelatedJobs(result);
        return result;
    }

    private String relatedJobsCacheKey(ResumeArchive archive, int page, int size) {
        String userId = CurrentUserContext.currentUserId().orElse("anonymous");
        String updatedHash = Integer.toHexString(safe(archive.updatedAt()).hashCode());
        return "related-jobs:" + userId + ":" + archive.id() + ":" + updatedHash + ":" + page + ":" + size;
    }

    private RelatedJobResult paginateRelatedJobs(RelatedJobResult result, int page, int size) {
        List<RelatedJob> pageJobs = pageItems(result.jobs(), page, size);
        return new RelatedJobResult(
                result.source(),
                result.keyword(),
                result.searchUrl(),
                pagedJobMessage(result.message(), page, size, pageJobs),
                pageJobs
        );
    }

    private List<RelatedJob> pageItems(List<RelatedJob> jobs, int page, int size) {
        List<RelatedJob> values = safeList(jobs);
        int from = (page - 1) * size;
        if (from >= values.size()) {
            return List.of();
        }
        int to = Math.min(values.size(), from + size);
        return List.copyOf(values.subList(from, to));
    }

    private String pagedJobMessage(String message, int page, int size, List<RelatedJob> jobs) {
        String suffix = " 当前显示第 " + page + " 页，每页 " + size + " 条。";
        if (safeList(jobs).isEmpty() && page > 1) {
            suffix += " 当前页暂无更多结果，可返回上一页或调整简历对应岗位。";
        }
        return safe(message) + suffix;
    }

    private JobKeywordPlan recommendJobKeywords(ResumeArchive archive, String resumeText) {
        List<String> localKeywords = localJobKeywords(archive, resumeText);
        if (!hasText(openAiApiKey) || !hasText(resumeText)) {
            return new JobKeywordPlan(localKeywords, "本地岗位推荐");
        }
        try {
            List<String> aiKeywords = recommendJobKeywordsWithAi(archive, resumeText);
            return new JobKeywordPlan(mergeKeywords(aiKeywords, localKeywords, 5), "AI岗位推荐");
        } catch (RuntimeException | IOException | InterruptedException error) {
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return new JobKeywordPlan(localKeywords, "本地岗位推荐");
        }
    }

    private List<String> recommendJobKeywordsWithAi(ResumeArchive archive, String resumeText) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("job-keyword-recommendation-system.txt");
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "job-keyword-recommendation-user.txt",
                Map.of(
                        "resumeName", safe(archive.name()),
                        "position", safe(archive.position()),
                        "resumeText", compactForPrompt(resumeText, 7000)
                ),
                "岗位推荐\n" + safe(archive.position()) + "\n" + resumeText
        );
        JsonNode root = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        List<String> keywords = new ArrayList<>();
        root.path("keywords").forEach(item -> {
            String keyword = item.isTextual() ? item.asText() : item.path("keyword").asText();
            addKeyword(keywords, keyword);
        });
        if (keywords.isEmpty()) {
            throw new IOException("OpenAI response has no usable job keywords");
        }
        return List.copyOf(keywords);
    }

    private List<String> localJobKeywords(ResumeArchive archive, String resumeText) {
        ResumeDocumentData resume = archive.resume();
        String explicitPosition = choose(
                archive.position(),
                resume == null ? "" : resume.title()
        );
        String text = clean(explicitPosition + " " + archive.name() + " " + resumeText);
        List<String> keywords = new ArrayList<>();

        addKeyword(keywords, normalizeJobKeyword(explicitPosition, text));
        if (containsAny(text, List.of("Java", "Spring Boot", "Spring Cloud", "MyBatis", "MySQL", "Redis", "微服务", "高并发"))) {
            addKeyword(keywords, "Java后端开发工程师");
            addKeyword(keywords, "后端开发工程师");
            addKeyword(keywords, "Java开发工程师");
        }
        if (containsAny(text, List.of("Vue", "Vue 3", "React", "TypeScript", "JavaScript", "Vite", "Webpack", "前端"))) {
            addKeyword(keywords, "前端开发工程师");
            if (containsAny(text, List.of("Vue", "Vue 3"))) {
                addKeyword(keywords, "Vue前端开发工程师");
            }
            if (containsAny(text, List.of("React"))) {
                addKeyword(keywords, "React前端开发工程师");
            }
        }
        if (containsAny(text, List.of("Node.js", "Node", "Express", "NestJS"))) {
            addKeyword(keywords, "Node.js后端开发工程师");
        }
        if (containsAny(text, List.of("Python", "Django", "Flask", "FastAPI"))) {
            addKeyword(keywords, "Python开发工程师");
        }
        if (containsAny(text, List.of("机器学习", "深度学习", "算法", "大模型", "NLP", "自然语言处理"))) {
            addKeyword(keywords, "算法工程师");
            addKeyword(keywords, "AI应用开发工程师");
        }
        if (containsAny(text, List.of("测试", "自动化测试", "接口测试", "性能测试"))) {
            addKeyword(keywords, "测试开发工程师");
        }
        if (containsAny(text, List.of("数据分析", "BI", "数据仓库", "数仓", "SQL"))) {
            addKeyword(keywords, "数据分析师");
        }
        addKeyword(keywords, normalizeJobKeyword(archive.name(), text));
        addKeyword(keywords, "软件开发工程师");
        return List.copyOf(keywords.stream().limit(5).toList());
    }

    private JobSearchAggregation searchJobsByKeywords(JobKeywordPlan keywordPlan, int limit) {
        int resolvedLimit = Math.max(1, Math.min(limit, MAX_JOB_SEARCH_LIMIT));
        List<String> plannedKeywords = keywordPlan == null ? List.of() : keywordPlan.keywords();
        String sourcePrefix = keywordPlan == null ? "本地岗位推荐" : keywordPlan.source();
        List<String> searchKeywords = plannedKeywords.isEmpty()
                ? List.of("软件开发工程师")
                : plannedKeywords.stream().filter(this::hasText).distinct().limit(5).toList();
        List<RelatedJob> detailJobs = new ArrayList<>();
        List<RelatedJob> searchEntries = new ArrayList<>();
        Set<String> seenDetailUrls = new LinkedHashSet<>();
        Set<String> seenSearchUrls = new LinkedHashSet<>();
        String firstSearchUrl = "";

        for (String keyword : searchKeywords) {
            RelatedJobResult partial = bossJobCrawlerService.findRelatedJobs(keyword, resolvedLimit);
            if (!hasText(firstSearchUrl)) {
                firstSearchUrl = partial.searchUrl();
            }
            for (RelatedJob job : safeList(partial.jobs())) {
                if (isSearchEntry(job)) {
                    addRelatedJob(searchEntries, seenSearchUrls, job, resolvedLimit);
                } else {
                    addRelatedJob(detailJobs, seenDetailUrls, job, resolvedLimit);
                }
            }
            if (detailJobs.size() >= resolvedLimit) {
                break;
            }
        }

        String label = String.join(" / ", searchKeywords);
        if (!detailJobs.isEmpty()) {
            List<RelatedJob> mixedJobs = new ArrayList<>(detailJobs);
            for (RelatedJob entry : searchEntries) {
                if (mixedJobs.size() >= resolvedLimit) {
                    break;
                }
                mixedJobs.add(entry);
            }
            String extraMessage = searchEntries.isEmpty() || detailJobs.size() >= resolvedLimit
                    ? ""
                    : " 真实岗位详情不足时，已补充相关平台搜索入口。";
            return new JobSearchAggregation(
                    List.copyOf(mixedJobs.stream().limit(resolvedLimit).toList()),
                    sourcePrefix,
                    label,
                    firstSearchUrl,
                    "已根据简历推荐岗位方向：" + label + "，并按这些关键词搜索到可打开的岗位详情。" + extraMessage
            );
        }
        return new JobSearchAggregation(
                List.copyOf(searchEntries.stream().limit(resolvedLimit).toList()),
                sourcePrefix + "搜索入口",
                label,
                firstSearchUrl,
                "已根据简历推荐岗位方向：" + label + "。招聘平台未返回可解析详情时，已提供多平台搜索入口。"
        );
    }

    public ProfileDiagnosis diagnoseProfile(ProfileDiagnosisRequest request) {
        PersonalProfile profile = request == null || request.profile() == null
                ? resumeDataService.getProfile()
                : request.profile();
        spendPoints("PROFILE_DIAGNOSIS", "个人资料 AI 诊断");
        if (hasText(openAiApiKey)) {
            try {
                return diagnoseProfileWithAi(profile);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                return localProfileDiagnosis(profile, "AI调用失败：" + safeErrorMessage(error) + "。请检查OPENAI_BASE_URL、网络代理或模型权限。已使用本地规则诊断。");
            }
        }
        return localProfileDiagnosis(profile, "未配置BIGO_AI_KEY，当前为本地规则诊断。");
    }

    public ProfileIntroduction writeProfileIntroduction(ProfileIntroductionRequest request) {
        PersonalProfile profile = request == null || request.profile() == null
                ? resumeDataService.getProfile()
                : request.profile();
        spendPoints("PROFILE_INTRODUCTION", "AI 撰写个人简介");
        if (hasText(openAiApiKey)) {
            try {
                return writeProfileIntroductionWithAi(profile);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                return localProfileIntroduction(profile, "AI暂时不可用，已根据当前资料生成。");
            }
        }
        return localProfileIntroduction(profile, "未配置AI密钥，已根据当前资料生成。");
    }

    public ResumeGenerationResult generateResume(GenerateResumeRequest request) {
        return generateResume(request, progress -> {
        });
    }

    public ResumeGenerationResult generateResume(
            GenerateResumeRequest request,
            Consumer<ResumeGenerationProgress> progressListener
    ) {
        long startedAt = System.nanoTime();
        String targetRole = clean(request == null ? "" : request.targetRole());
        String templateTitle = clean(request == null ? "" : request.templateTitle());
        List<ResumeGenerationAnswer> answers = safeList(request == null ? null : request.answers());
        reportProgress(progressListener, new ResumeGenerationProgress("content", 8, "正在读取你的个人资料、教育经历、项目和技能。"));
        log.info("Resume generation started: role={}, template={}, answers={}, aiConfigured={}",
                targetRole, templateTitle, answers.size(), hasText(openAiApiKey));
        log.info("Resume source data loading started: role={}", targetRole);
        ResumeDocumentData resume = resumeDataService.buildResumeFromCurrentData(targetRole);
        reportProgress(progressListener, new ResumeGenerationProgress("content", 18, "资料读取完成，正在准备 AI 优化内容。"));
        log.info("Resume source data loading completed: role={}, elapsedMs={}", targetRole, elapsedMillis(startedAt));
        try {
            reportProgress(progressListener, new ResumeGenerationProgress("content", 25, "AI 正在分析岗位要求并重写简历内容，这一步可能需要较长时间。"));
            log.info("Resume content optimization started: role={}", targetRole);
            resume = enrichResumeWithGuidance(resume, targetRole, answers);
            reportProgress(progressListener, new ResumeGenerationProgress("content", 58, "AI 内容优化完成，正在排版简历。"));
            log.info("Resume content optimization completed: role={}, elapsedMs={}", targetRole, elapsedMillis(startedAt));
        } catch (RuntimeException | IOException | InterruptedException error) {
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.error("Resume content optimization failed: role={}, elapsedMs={}, reason={}",
                    targetRole, elapsedMillis(startedAt), safeErrorMessage(error), error);
            throw new IllegalStateException(
                    "AI简历优化失败：" + safeErrorMessage(error)
                            + "。本次没有使用未经优化的原始资料，请检查AI配置或稍后重试。",
                    error
            );
        }
        reportProgress(progressListener, new ResumeGenerationProgress("pdf", 72, "正在生成 PDF 并保存到你的简历库。"));
        ResumeDocumentData saved = resumeDataService.saveGeneratedResume(resume);
        ResumeArchive archive = resumeDataService.archiveGeneratedResume(saved, templateTitle, targetRole);
        reportProgress(progressListener, new ResumeGenerationProgress("save", 88, "PDF 已保存，正在进行岗位匹配评定。"));
        log.info("Resume generation archived: archiveId={}, role={}, elapsedMs={}",
                archive.id(), targetRole, elapsedMillis(startedAt));
        return new ResumeGenerationResult(saved, null, archive.id());
    }

    public record ResumeGenerationProgress(String stage, int progress, String message) {
    }

    private void reportProgress(Consumer<ResumeGenerationProgress> listener, ResumeGenerationProgress progress) {
        if (listener == null || progress == null) {
            return;
        }
        try {
            listener.accept(progress);
        } catch (RuntimeException error) {
            log.warn("Resume generation progress update failed: {}", error.getMessage());
        }
    }

    public ResumeGenerationGuidance guideResumeGeneration(ResumeGenerationGuidanceRequest request) {
        String targetRole = clean(request == null ? "" : request.targetRole());
        ResumeDocumentData resume = request != null && request.currentResume() != null
                ? request.currentResume()
                : resumeDataService.buildResumeFromCurrentData(targetRole);
        List<ResumeGenerationAnswer> answers = safeList(request == null ? null : request.answers());
        boolean deepen = request != null && Boolean.TRUE.equals(request.deepen());
        spendPoints("RESUME_GUIDANCE", deepen ? "AI 深度引导补充简历信息" : "AI 简历生成引导");
        if (hasText(openAiApiKey)) {
            try {
                return guideResumeGenerationWithAi(resume, targetRole, answers, deepen);
            } catch (RuntimeException | IOException | InterruptedException error) {
                if (error instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                return localResumeGenerationGuidance(resume, targetRole, answers, deepen,
                        "AI暂时不可用，先用当前资料完成引导。你补充的内容仍会用于本次简历生成。");
            }
        }
        return localResumeGenerationGuidance(resume, targetRole, answers, deepen,
                "当前未配置AI密钥，先根据简历完整度进行引导。你补充的内容仍会用于本次简历生成。");
    }

    private ResumeGenerationGuidance guideResumeGenerationWithAi(
            ResumeDocumentData resume,
            String targetRole,
            List<ResumeGenerationAnswer> answers,
            boolean deepen
    ) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("resume-generation-guidance-system.txt");
        String currentResumeText = resumeText(resume);
        String answerText = generationAnswersText(answers);
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "resume-generation-guidance-user.txt",
                Map.of(
                        "targetRole", safe(targetRole),
                        "resumeText", compactForPrompt(currentResumeText, 9000),
                        "answers", compactForPrompt(answerText, 7000),
                        "progress", String.valueOf(resumeCompleteness(resume)),
                        "deepeningMode", deepen ? "是。上一版评分偏低，本轮必须继续挖掘新的项目证据、技术深度或量化成果，除非确实没有可补充事实，否则不要直接返回 READY。" : "否。资料足够时可以直接返回 READY。"
                ),
                "简历生成引导\n" + safe(targetRole) + "\n" + currentResumeText + "\n" + answerText
        );
        JsonNode root = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        boolean ready = root.path("ready").asBoolean(false);
        List<ResumeGenerationQuestion> questions = generationQuestions(root.path("questions"));
        if (deepen && ready && questions.isEmpty()) {
            throw new IOException("深度挖掘模式需要继续获取新的经历证据");
        }
        if (!ready && questions.isEmpty()) {
            throw new IOException("OpenAI response has no usable generation questions");
        }
        return new ResumeGenerationGuidance(
                ready ? "READY" : "QUESTIONS",
                "AI模型返回",
                choose(root.path("message").asText(), ready ? "当前资料已经可以生成简历。" : "再补充几项真实经历，简历会更有说服力。"),
                questions,
                clamp(root.path("progress").canConvertToInt() ? root.path("progress").asInt() : resumeCompleteness(resume), 0, 100)
        );
    }

    private ResumeGenerationGuidance localResumeGenerationGuidance(
            ResumeDocumentData resume,
            String targetRole,
            List<ResumeGenerationAnswer> answers,
            boolean deepen,
            String message
    ) {
        int answeredCount = safeList(answers).stream().filter(answer -> hasText(answer == null ? "" : answer.answer())).toList().size();
        int progress = deepen
                ? Math.min(95, Math.max(resumeCompleteness(resume), answeredCount * 18))
                : Math.max(resumeCompleteness(resume), Math.min(95, answeredCount * 18));
        if (!deepen && (isResumeReady(resume) || answeredCount >= 3)) {
            return new ResumeGenerationGuidance(
                    "READY",
                    "本地规则返回",
                    "资料已经具备生成条件，可以继续生成；回答内容会用于优化本次简历。",
                    List.of(),
                    Math.max(progress, 80)
            );
        }
        Set<String> answeredIds = safeList(answers).stream()
                .filter(answer -> answer != null && hasText(answer.answer()))
                .map(ResumeGenerationAnswer::questionId)
                .collect(java.util.stream.Collectors.toSet());
        if (deepen && answeredIds.containsAll(Set.of("impact-proof", "technical-depth", "role-contribution"))) {
            return new ResumeGenerationGuidance(
                    "READY",
                    "本地规则返回",
                    "已经完成一轮深度挖掘，可以重新生成简历。",
                    List.of(),
                    Math.max(progress, 90)
            );
        }
        List<ResumeGenerationQuestion> questions = new ArrayList<>();
        if (deepen) {
            addGenerationQuestion(questions, answeredIds, "impact-proof", "量化成果",
                    "这段经历最终带来了什么变化？请尽量描述数量、耗时、性能、效率、覆盖范围或用户反馈；没有数字也可以说明前后差异。",
                    "只描述真实观察到的结果，不确定的数字不要猜。", "例如：处理时间从……变为……，或让……流程减少了……步骤。");
            addGenerationQuestion(questions, answeredIds, "technical-depth", "技术深度",
                    "在这段经历中，你亲自解决过最棘手的技术问题是什么？当时为什么选择这个方案，具体如何落地？",
                    "请说明问题、技术选择和你的实际操作，不要只罗列技术名词。", "例如：遇到……问题，我通过……定位并采用……解决。");
            addGenerationQuestion(questions, answeredIds, "role-contribution", "个人贡献",
                    "如果把这段经历拆开，你本人独立完成了哪些部分？哪些部分是与他人协作完成的？",
                    "突出你的具体贡献，避免只描述团队做了什么。", "例如：我独立负责……，并与……协作完成……。");
        }
        if (safeList(resume.projects()).isEmpty() && safeList(resume.work()).isEmpty()) {
            addGenerationQuestion(questions, answeredIds, "project-evidence", "项目经历",
                    "请挑一个与你想投递岗位最相关的项目，说明项目要解决什么问题、你负责什么、用了哪些技术、最后结果如何？",
                    "不需要写得像简历，按自己的话描述即可。", "例如：我负责了……，使用……解决了……，最后……");
        }
        if (!hasText(resume.summary()) || resume.summary().length() < 60) {
            addGenerationQuestion(questions, answeredIds, "strength-proof", "个人优势",
                    "在学习、实习或项目中，哪件事最能证明你的优势？请说明当时的任务、你的做法和结果。",
                    "优先回答你亲自做过的事情，不确定数字可以描述变化或影响。", "例如：原来……，我通过……，后来……");
        }
        if (safeList(resume.skills()).size() < 3) {
            addGenerationQuestion(questions, answeredIds, "technical-depth", "技能证据",
                    "围绕「" + choose(targetRole, "目标岗位") + "」，你真正使用过哪些技术或工具？分别在哪个场景中用过？",
                    "只填写真实使用过的技术，不需要罗列没有实践的关键词。", "例如：在……项目中使用过……，主要用于……");
        }
        if (questions.size() < 5) {
            addGenerationQuestion(questions, answeredIds, "collaboration-result", "协作成果",
                    "有没有一次你和同学、同事或其他成员协作完成任务的经历？你具体承担了什么，结果怎样？",
                    "可以是课程设计、实习任务、社团项目或个人项目。", "例如：我负责……，和……协作，最终……");
        }
        if (questions.size() < 5) {
            addGenerationQuestion(questions, answeredIds, "skill-scenario", "技术栈场景",
                    "请从最熟悉的一项语言或技术说起：你实际使用过哪些框架、组件或工具？在哪个项目中解决了什么问题？",
                    "不要只写技术名称，请说明语言、框架、使用场景和你亲自完成的部分。",
                    "例如：使用 Python 的 Flask/FastAPI 开发……接口，负责……并解决了……问题。");
        }
        return new ResumeGenerationGuidance(
                "QUESTIONS",
                "本地规则返回",
                message.trim(),
                List.copyOf(questions.stream().limit(5).toList()),
                progress
        );
    }

    private void addGenerationQuestion(
            List<ResumeGenerationQuestion> questions,
            Set<String> answeredIds,
            String id,
            String category,
            String question,
            String hint,
            String placeholder
    ) {
        if (!answeredIds.contains(id) && questions.stream().noneMatch(item -> id.equals(item.id()))) {
            questions.add(new ResumeGenerationQuestion(id, category, question, hint, placeholder));
        }
    }

    private List<ResumeGenerationQuestion> generationQuestions(JsonNode node) {
        List<ResumeGenerationQuestion> questions = new ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(item -> {
                String id = clean(item.path("id").asText());
                String question = clean(item.path("question").asText());
                if (hasText(id) && hasText(question)) {
                    questions.add(new ResumeGenerationQuestion(
                            id,
                            choose(item.path("category").asText(), "经历挖掘"),
                            compactForAnswer(question, 240),
                            compactForAnswer(item.path("hint").asText(), 180),
                            compactForAnswer(item.path("placeholder").asText(), 180)
                    ));
                }
            });
        }
        return List.copyOf(questions.stream().limit(5).toList());
    }

    private ResumeDocumentData enrichResumeWithGuidance(
            ResumeDocumentData current,
            String targetRole,
            List<ResumeGenerationAnswer> answers
    ) throws IOException, InterruptedException {
        if (!hasText(openAiApiKey)) {
            throw new IOException("未配置BIGO_AI_KEY，无法进行AI内容优化");
        }
        String systemPrompt = promptTemplateService.load("resume-generation-enhancement-system.txt");
        String currentResumeText = resumeText(current);
        String answerText = generationAnswersText(answers);
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "resume-generation-enhancement-user.txt",
                Map.of(
                        "targetRole", safe(targetRole),
                        "currentResume", compactForPrompt(objectMapper.writeValueAsString(current), 10000),
                        "resumeText", compactForPrompt(currentResumeText, 9000),
                        "answers", compactForPrompt(answerText, 8000)
                ),
                "简历生成与岗位适配\n" + safe(targetRole) + "\n" + currentResumeText + "\n" + answerText,
                4,
                5000
        );
        JsonNode root = callJsonCompletion(systemPrompt, userPrompt, resumeGenerationTimeoutSeconds);
        JsonNode resumeNode = root.has("resume") ? root.path("resume") : root;
        ResumeDocumentData enhanced = parseResumeEnhancement(current, resumeNode, targetRole);
        if (enhanced == null) {
            throw new IOException("AI返回中没有可用的简历优化内容");
        }
        ResumeDocumentData merged = mergeGuidedResume(current, enhanced, targetRole);
        if (!hasMeaningfulEnhancement(current, merged, answers)) {
            throw new IOException("AI返回的简历没有产生有效优化，已停止生成");
        }
        return merged;
    }

    private ResumeDocumentData parseResumeEnhancement(
            ResumeDocumentData current,
            JsonNode node,
            String targetRole
    ) throws IOException {
        if (node == null || !node.isObject()) {
            throw new IOException("AI返回的简历优化内容不是对象");
        }
        // 兼容旧格式，同时优先使用只返回变更字段的紧凑格式，降低模型输出耗时。
        if (node.has("contacts") || node.has("education") || node.has("educations")) {
            ResumeDocumentData fullResume = objectMapper.treeToValue(node, ResumeDocumentData.class);
            return fullResume == null ? null : fullResume;
        }
        String summary = choose(node.path("summary").asText(), current.summary());
        List<String> skills = node.has("skills")
                ? textList(node.path("skills"), 12)
                : safeList(current.skills());
        List<ProjectItem> projects = mergeProjectPatches(current.projects(), node.path("projects"), node.path("newProjects"));
        List<WorkItem> work = mergeWorkPatches(current.work(), node.path("work"), node.path("newWork"));
        if (!hasText(summary) && skills.isEmpty() && projects.isEmpty() && work.isEmpty()) {
            throw new IOException("AI返回中没有可用的简历优化字段");
        }
        return new ResumeDocumentData(
                current.name(),
                choose(targetRole, current.title()),
                safeList(current.contacts()),
                summary,
                skills,
                projects,
                work,
                current.education(),
                safeList(current.educations()),
                current.photoUrl(),
                current.photoStorageKey()
        );
    }

    private List<ProjectItem> mergeProjectPatches(
            List<ProjectItem> current,
            JsonNode patches,
            JsonNode newProjects
    ) {
        List<ProjectItem> merged = new ArrayList<>(safeList(current));
        if (patches != null && patches.isArray()) {
            patches.forEach(item -> {
                int index = item.path("index").canConvertToInt() ? item.path("index").asInt(-1) : -1;
                List<String> bullets = textList(item.path("bullets"), 5);
                if (index >= 0 && index < merged.size()) {
                    ProjectItem existing = merged.get(index);
                    merged.set(index, new ProjectItem(
                            choose(item.path("name").asText(), existing.name()),
                            choose(item.path("role").asText(), existing.role()),
                            choose(item.path("period").asText(), existing.period()),
                            bullets.isEmpty() ? safeList(existing.bullets()) : bullets
                    ));
                }
            });
        }
        addNewProjects(merged, newProjects);
        return List.copyOf(merged);
    }

    private void addNewProjects(List<ProjectItem> projects, JsonNode newProjects) {
        if (newProjects == null || !newProjects.isArray()) {
            return;
        }
        newProjects.forEach(item -> {
            String name = clean(item.path("name").asText());
            List<String> bullets = textList(item.path("bullets"), 5);
            if (hasText(name) && !bullets.isEmpty()) {
                projects.add(new ProjectItem(
                        name,
                        clean(item.path("role").asText()),
                        clean(item.path("period").asText()),
                        bullets
                ));
            }
        });
    }

    private List<WorkItem> mergeWorkPatches(
            List<WorkItem> current,
            JsonNode patches,
            JsonNode newWork
    ) {
        List<WorkItem> merged = new ArrayList<>(safeList(current));
        if (patches != null && patches.isArray()) {
            patches.forEach(item -> {
                int index = item.path("index").canConvertToInt() ? item.path("index").asInt(-1) : -1;
                List<String> bullets = textList(item.path("bullets"), 5);
                if (index >= 0 && index < merged.size()) {
                    WorkItem existing = merged.get(index);
                    merged.set(index, new WorkItem(
                            choose(item.path("company").asText(), existing.company()),
                            choose(item.path("period").asText(), existing.period()),
                            choose(item.path("role").asText(), existing.role()),
                            bullets.isEmpty() ? safeList(existing.bullets()) : bullets
                    ));
                }
            });
        }
        addNewWork(merged, newWork);
        return List.copyOf(merged);
    }

    private void addNewWork(List<WorkItem> work, JsonNode newWork) {
        if (newWork == null || !newWork.isArray()) {
            return;
        }
        newWork.forEach(item -> {
            String company = clean(item.path("company").asText());
            String role = clean(item.path("role").asText());
            List<String> bullets = textList(item.path("bullets"), 5);
            if ((hasText(company) || hasText(role)) && !bullets.isEmpty()) {
                work.add(new WorkItem(
                        company,
                        clean(item.path("period").asText()),
                        role,
                        bullets
                ));
            }
        });
    }

    private ResumeDocumentData mergeGuidedResume(ResumeDocumentData current, ResumeDocumentData enhanced, String targetRole) {
        List<String> skills = safeList(enhanced.skills()).isEmpty() ? safeList(current.skills()) : safeList(enhanced.skills());
        return new ResumeDocumentData(
                choose(enhanced.name(), current.name()),
                choose(targetRole, choose(enhanced.title(), current.title())),
                safeList(current.contacts()),
                choose(enhanced.summary(), current.summary()),
                normalizeSkillExpressions(skills),
                safeList(enhanced.projects()).isEmpty() ? safeList(current.projects()) : safeList(enhanced.projects()),
                safeList(enhanced.work()).isEmpty() ? safeList(current.work()) : safeList(enhanced.work()),
                hasEducationContent(enhanced.education()) ? enhanced.education() : current.education(),
                safeList(enhanced.educations()).isEmpty() ? safeList(current.educations()) : safeList(enhanced.educations()),
                current.photoUrl(),
                current.photoStorageKey()
        );
    }

    private List<String> normalizeSkillExpressions(List<String> skills) {
        List<String> values = new ArrayList<>(new LinkedHashSet<>(safeList(skills).stream()
                .map(this::clean)
                .filter(this::hasText)
                .toList()));
        values = combineSkillFamily(values, "Python", List.of("Flask", "FastAPI", "Django"));
        values = combineSkillFamily(values, "Java", List.of(
                "Spring Boot", "Spring Cloud", "Spring MVC", "Spring Security", "MyBatis", "MyBatis-Plus", "JPA", "Hibernate"
        ));
        values = combineSkillFamily(values, "JavaScript", List.of("Vue", "Vue.js", "Vue 3", "React", "TypeScript", "Node.js"));
        values = combineSkillFamily(values, "Go", List.of("Gin", "GORM", "Go-Zero"));
        return List.copyOf(values);
    }

    private List<String> combineSkillFamily(List<String> skills, String language, List<String> relatedSkills) {
        int languageIndex = -1;
        for (int index = 0; index < skills.size(); index++) {
            if (sameSkill(skills.get(index), language)) {
                languageIndex = index;
                break;
            }
        }
        if (languageIndex < 0) {
            return skills;
        }

        List<String> matched = new ArrayList<>();
        for (String skill : skills) {
            for (String relatedSkill : relatedSkills) {
                if (sameSkill(skill, relatedSkill) && matched.stream().noneMatch(item -> sameSkill(item, relatedSkill))) {
                    matched.add(relatedSkill);
                    break;
                }
            }
        }
        if (matched.isEmpty()) {
            return skills;
        }

        String combined = language + "（" + String.join("、", matched) + "）";
        List<String> normalized = new ArrayList<>();
        for (int index = 0; index < skills.size(); index++) {
            String skill = skills.get(index);
            if (index == languageIndex) {
                normalized.add(combined);
            } else if (relatedSkills.stream().noneMatch(relatedSkill -> sameSkill(skill, relatedSkill))) {
                normalized.add(skill);
            }
        }
        return normalized;
    }

    private boolean sameSkill(String first, String second) {
        return clean(first).toLowerCase(Locale.ROOT).replaceAll("[\\s._/-]+", "")
                .equals(clean(second).toLowerCase(Locale.ROOT).replaceAll("[\\s._/-]+", ""));
    }

    private boolean hasEducationContent(Education education) {
        return education != null && (hasText(education.school()) || hasText(education.major()) || hasText(education.period()));
    }

    private boolean hasMeaningfulEnhancement(
            ResumeDocumentData current,
            ResumeDocumentData enhanced,
            List<ResumeGenerationAnswer> answers
    ) {
        boolean contentChanged = !sameText(current.summary(), enhanced.summary())
                || !safeList(current.skills()).equals(safeList(enhanced.skills()))
                || !safeList(current.projects()).equals(safeList(enhanced.projects()))
                || !safeList(current.work()).equals(safeList(enhanced.work()))
                || !sameEducation(current.education(), enhanced.education())
                || !safeList(current.educations()).equals(safeList(enhanced.educations()));
        if (!contentChanged) {
            return false;
        }
        String enhancedText = resumeText(enhanced);
        return safeList(answers).stream()
                .filter(answer -> answer != null && hasText(answer.answer()))
                .map(ResumeGenerationAnswer::answer)
                .map(String::trim)
                .filter(answer -> answer.length() >= 24)
                .noneMatch(answer -> containsIgnoreCase(enhancedText, answer));
    }

    private boolean sameText(String first, String second) {
        return clean(first).replaceAll("\\s+", "").equals(clean(second).replaceAll("\\s+", ""));
    }

    private boolean sameEducation(Education first, Education second) {
        if (first == second) {
            return true;
        }
        if (first == null || second == null) {
            return false;
        }
        return sameText(first.school(), second.school())
                && sameText(first.major(), second.major())
                && sameText(first.period(), second.period());
    }

    private String generationAnswersText(List<ResumeGenerationAnswer> answers) {
        return safeList(answers).stream()
                .filter(answer -> answer != null && hasText(answer.answer()))
                .map(answer -> "问题：" + clean(answer.question()) + "\n回答：" + clean(answer.answer()))
                .collect(java.util.stream.Collectors.joining("\n\n"));
    }

    private boolean isResumeReady(ResumeDocumentData resume) {
        if (resume == null || resumeCompleteness(resume) < 75) {
            return false;
        }
        boolean hasEvidence = !safeList(resume.projects()).isEmpty() || !safeList(resume.work()).isEmpty();
        boolean hasSummary = hasText(resume.summary()) && resume.summary().length() >= 60;
        boolean hasSkills = safeList(resume.skills()).size() >= 3;
        return hasEvidence && hasSummary && hasSkills;
    }

    private int resumeCompleteness(ResumeDocumentData resume) {
        if (resume == null) {
            return 0;
        }
        int total = 7;
        int completed = 0;
        if (hasText(resume.name())) completed++;
        if (hasText(resume.title())) completed++;
        if (hasText(resume.summary()) && resume.summary().length() >= 60) completed++;
        if (safeList(resume.skills()).size() >= 3) completed++;
        if (!safeList(resume.projects()).isEmpty() || !safeList(resume.work()).isEmpty()) completed++;
        if (resume.education() != null && hasText(resume.education().school())) completed++;
        if (!safeList(resume.contacts()).isEmpty()) completed++;
        return Math.round(completed * 100.0f / total);
    }

    private HelpAssistantAnswer answerHelpQuestionWithAi(
            ResumeRagPromptService.RenderedRagPrompt userPrompt,
            String question
    ) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("help-assistant-system.txt");
        String answer = compactForAnswer(callChatCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds), 600);
        if (!hasText(answer)) {
            throw new IOException("OpenAI response content is empty");
        }
        String ragContext = resumeRagService.retrieveContext(question, 5);
        List<String> references = ragReferences(ragContext);
        return new HelpAssistantAnswer(
                "AI模型返回",
                answer,
                references,
                hasText(ragContext)
        );
    }

    private HelpAssistantAnswer localHelpAnswer(String question, String ragContext, List<String> references, String source) {
        String answer;
        if (containsAny(question, List.of("实习", "普通院校", "双非", "秋招", "校招", "offer", "就业", "求职成功"))) {
            answer = "有可能。实习和学校背景会影响起点，但不是拿到 offer 的唯一条件。建议围绕目标岗位补足 1 到 2 个能讲清个人贡献的项目，准备技术基础、项目追问和笔试，并用简历突出技术选择、问题解决过程与结果。";
        } else if (containsAny(question, List.of("上传", "用户添加", "原始", "隐私", "打码", "脱敏", "泄露", "手机号", "邮箱"))) {
            answer = "上传或生成的简历在公开分享页默认展示脱敏 PDF 和首页缩略图，姓名、手机号、邮箱等会打码。查看者申请联系方式并由作者批准后可查看授权内容；作者本人可在“我的简历”下载完整原文件。扫描版 PDF 需先转换为可选择文字的文件。";
        } else if (containsAny(question, List.of("生成", "HR", "hr", "分享", "下载", "二维码"))) {
            answer = "简历生成在后台进行，进度和结果可在“我的简历”查看，作者可以下载完整 PDF。分享链接和二维码默认提供脱敏预览，完整联系方式需由查看者申请并获得作者批准后查看。";
        } else if (containsAny(question, List.of("社区", "点赞", "收藏", "评论", "公开"))) {
            answer = "简历设为公开后会出现在其他用户的简历社区中，支持点赞、收藏和评论；自己的公开简历数据在“我的简历”查看。";
        } else if (containsAny(question, List.of("通知", "提醒", "铃铛"))) {
            answer = "右上角通知会展示他人对你公开简历的点赞、收藏和评论，打开通知后会自动标记为已读。";
        } else if (containsAny(question, List.of("RAG", "rag", "知识库", "学习", "向量", "资料", "参考"))) {
            answer = "系统会参考简历样例、历史简历、复制过的JD、相关岗位和导入文件，用来提升评分、匹配和问答质量。";
        } else if (containsAny(question, List.of("AI", "ai", "失败", "超时", "key", "Key", "配置"))) {
            answer = "AI能力依赖 BIGO_AI_KEY、OPENAI_BASE_URL 和模型配置；调用失败时系统会返回原因并尽量使用本地规则兜底。";
        } else if (hasText(ragContext)) {
            answer = "我查到了相关说明。建议先定位对应模块，或补充更具体的问题，例如“如何分享简历”或“系统会参考哪些资料”。";
        } else {
            answer = "暂未找到明确说明。你可以描述具体页面或操作，我会根据系统已有功能继续排查。";
        }
        return new HelpAssistantAnswer(source, answer, references, hasText(ragContext));
    }

    private List<String> ragReferences(String ragContext) {
        List<String> references = new ArrayList<>();
        for (String line : safe(ragContext).split("\\R")) {
            String text = line.trim();
            if (text.startsWith("【参考") && text.endsWith("】")) {
                references.add(text.substring(1, text.length() - 1));
            }
        }
        return references.stream().limit(4).toList();
    }

    private JdAnalysis analyzeJdWithAi(JdAnalysisRequest request) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("jd-analysis-system.txt");
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "jd-analysis-user.txt",
                Map.of(
                        "title", safe(request.title()),
                        "company", safe(request.company()),
                        "rawDescription", safe(request.rawDescription())
                ),
                "岗位JD分析\n" + safe(request.title()) + "\n" + safe(request.rawDescription()),
                4,
                5000
        );
        JsonNode analysis = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        List<JdSkill> skills = parseJdSkills(analysis.path("skills"));
        List<String> keywords = textList(analysis.path("keywords"), 12);
        if (keywords.isEmpty()) {
            keywords = skills.stream()
                    .map(JdSkill::label)
                    .filter(this::hasText)
                    .limit(12)
                    .toList();
        }
        String summary = clean(analysis.path("summary").asText());
        List<String> experienceRequirements = textList(analysis.path("experienceRequirements"), 6);
        List<String> bonus = textList(analysis.path("bonus"), 6);
        List<JdHardRequirement> hardRequirements = parseJdHardRequirements(analysis.path("hardRequirements"));
        List<JdTechnologyCluster> technologyClusters = parseJdTechnologyClusters(analysis.path("technologyClusters"));
        List<String> hiddenRequirements = textList(analysis.path("hiddenRequirements"), 6);
        List<String> verificationQuestions = textList(analysis.path("verificationQuestions"), 6);
        if (!hasText(summary) && keywords.isEmpty() && skills.isEmpty()) {
            throw new IOException("OpenAI response has no usable JD analysis fields");
        }
        return enrichJdAnalysis(request, new JdAnalysis(
                "AI模型返回",
                choose(summary, summarizeJd(request, keywords)),
                keywords,
                skills,
                experienceRequirements,
                bonus,
                hardRequirements,
                technologyClusters,
                hiddenRequirements,
                verificationQuestions
        ));
    }

    private JdAnalysis localJdAnalysis(JdAnalysisRequest request, String source) {
        String rawText = clean(request.rawDescription());
        List<String> keywords = extractKeywords(rawText);
        return enrichJdAnalysis(request, new JdAnalysis(
                source,
                summarizeJd(request, keywords),
                keywords,
                keywords.stream()
                        .limit(8)
                        .map(keyword -> new JdSkill(keyword, priorityOf(rawText, keyword), percentOf(rawText, keyword)))
                        .toList(),
                extractSentences(rawText, List.of("经验", "年", "学历", "本科", "硕士", "职责", "要求")),
                extractSentences(rawText, List.of("加分", "优先", "熟悉", "了解", "最佳")),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        ));
    }

    private JdAnalysis emptyJdAnalysis() {
        return new JdAnalysis("", "", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private JdAnalysis enrichJdAnalysis(JdAnalysisRequest request, JdAnalysis analysis) {
        String rawText = clean(request == null ? "" : request.rawDescription());
        List<String> keywords = safeList(analysis.keywords());
        List<JdHardRequirement> hardRequirements = safeList(analysis.hardRequirements());
        List<JdTechnologyCluster> technologyClusters = safeList(analysis.technologyClusters());
        List<String> hiddenRequirements = safeList(analysis.hiddenRequirements());
        List<String> verificationQuestions = safeList(analysis.verificationQuestions());
        if (hardRequirements.isEmpty()) {
            hardRequirements = inferHardRequirements(request, rawText, keywords);
        }
        if (technologyClusters.isEmpty()) {
            technologyClusters = inferTechnologyClusters(request, rawText, keywords);
        }
        if (hiddenRequirements.isEmpty()) {
            hiddenRequirements = inferHiddenRequirements(rawText);
        }
        if (verificationQuestions.isEmpty()) {
            verificationQuestions = inferVerificationQuestions(rawText, technologyClusters);
        }
        return new JdAnalysis(
                analysis.source(),
                analysis.summary(),
                keywords,
                safeList(analysis.skills()),
                safeList(analysis.experienceRequirements()),
                safeList(analysis.bonus()),
                hardRequirements,
                technologyClusters,
                hiddenRequirements,
                verificationQuestions
        );
    }

    private List<JdHardRequirement> parseJdHardRequirements(JsonNode node) {
        if (!node.isArray()) {
            return List.of();
        }
        List<JdHardRequirement> values = new ArrayList<>();
        node.forEach(item -> {
            String requirement = clean(item.path("requirement").asText());
            if (!hasText(requirement)) {
                requirement = clean(item.asText());
            }
            if (!hasText(requirement)) {
                return;
            }
            addHardRequirement(
                    values,
                    requirement,
                    choose(clean(item.path("type").asText()), "JD明确"),
                    clean(item.path("evidence").asText()),
                    choose(clean(item.path("confidence").asText()), "中")
            );
        });
        return values.stream().limit(8).toList();
    }

    private List<JdTechnologyCluster> parseJdTechnologyClusters(JsonNode node) {
        if (!node.isArray()) {
            return List.of();
        }
        List<JdTechnologyCluster> values = new ArrayList<>();
        node.forEach(item -> {
            String category = clean(item.path("category").asText());
            String core = clean(item.path("core").asText());
            List<String> relatedStack = textList(item.path("relatedStack"), 8);
            String reasoning = clean(item.path("reasoning").asText());
            if (!hasText(core) && relatedStack.isEmpty()) {
                return;
            }
            addTechnologyCluster(values, choose(category, "技术栈"), choose(core, "待核验技术栈"), relatedStack, reasoning);
        });
        return values.stream().limit(6).toList();
    }

    private List<JdHardRequirement> inferHardRequirements(JdAnalysisRequest request, String rawText, List<String> keywords) {
        List<JdHardRequirement> values = new ArrayList<>();
        for (String sentence : extractSentences(rawText, List.of("必须", "要求", "熟练", "精通", "至少", "本科", "硕士", "博士", "年以上", "优先"))) {
            addHardRequirement(values, compact(sentence), "JD明确", "原文提到：" + compact(sentence), "高");
        }

        String context = clean((request == null ? "" : request.title()) + " " + rawText);
        boolean backend = containsAny(context, List.of("后端", "服务端", "Java开发", "后端开发", "服务开发"));
        boolean frontend = containsAny(context, List.of("前端", "Web开发", "页面开发"));
        if (backend) {
            addHardRequirement(values, "具备服务端接口开发与线上交付能力", "岗位推断", "岗位名称或职责出现后端/服务端开发，需核验是否能独立完成接口设计、开发和交付。", "高");
        }
        if (frontend) {
            addHardRequirement(values, "具备前端应用开发与工程化交付能力", "岗位推断", "岗位名称或职责出现前端/Web开发，需核验组件、构建和发布能力。", "高");
        }
        if (backend && containsIgnoreCase(context, "Java")) {
            addHardRequirement(values, "具备 Java Web 生态的工程化开发能力", "岗位推断", "JD 提到 Java 后端开发；通常需要核验 Spring Boot、数据库访问和常用中间件的真实项目经验，但这些不代表招聘方已经明示。", "中");
        }
        if (backend && containsIgnoreCase(context, "Python")) {
            addHardRequirement(values, "具备 Django、FastAPI 等 Python 服务框架的实际开发能力", "生态推断", "JD 提到 Python 后端开发；具体框架需要以招聘方技术栈或面试要求为准。", "中");
        }
        if (backend && containsAny(context, List.of("高并发", "性能", "分布式", "微服务", "稳定性"))) {
            addHardRequirement(values, "具备缓存、消息队列、数据库和服务治理等分布式基础能力", "场景推断", "JD 出现高并发、性能、分布式或稳定性场景，通常需要解释流量、异步和故障治理方案。", "中");
        }
        if (containsAny(context, List.of("搜索", "检索", "全文", "日志", "推荐"))) {
            addHardRequirement(values, "具备搜索或检索链路设计能力", "场景推断", "JD 出现搜索、检索、全文、日志或推荐场景，建议核验倒排索引、分词和数据同步方案。", "中");
        }
        if (values.isEmpty() && !keywords.isEmpty()) {
            addHardRequirement(values, "能够将 JD 中的核心技术用于真实项目交付", "岗位推断", "当前 JD 只提供了技术线索，尚未给出足够明确的硬性条件。", "低");
        }
        return values.stream().limit(8).toList();
    }

    private List<JdTechnologyCluster> inferTechnologyClusters(JdAnalysisRequest request, String rawText, List<String> keywords) {
        List<JdTechnologyCluster> values = new ArrayList<>();
        String context = clean((request == null ? "" : request.title()) + " " + rawText);
        boolean backend = containsAny(context, List.of("后端", "服务端", "Java开发", "后端开发", "服务开发"));
        if (backend && containsIgnoreCase(context, "Java")) {
            List<String> related = new ArrayList<>();
            addIfMissing(related, "Spring Boot", true);
            addIfMissing(related, "Spring MVC", true);
            addIfMissing(related, "MyBatis / JPA", true);
            addIfMissing(related, "Redis", containsAny(context, List.of("缓存", "高并发", "性能", "会话")));
            addIfMissing(related, "RocketMQ / Kafka / RabbitMQ", containsAny(context, List.of("消息", "异步", "削峰", "解耦", "订单", "支付")));
            addIfMissing(related, "Elasticsearch", containsAny(context, List.of("搜索", "检索", "全文", "日志", "推荐")));
            addIfMissing(related, "Spring Cloud / 服务治理", containsAny(context, List.of("微服务", "分布式", "服务治理")));
            addIfMissing(related, "Redis（常见扩展）", !containsAny(context, List.of("缓存", "高并发", "性能", "会话")));
            addIfMissing(related, "RocketMQ / Kafka / RabbitMQ（场景扩展）", !containsAny(context, List.of("消息", "异步", "削峰", "解耦", "订单", "支付")));
            addIfMissing(related, "Elasticsearch（场景扩展）", !containsAny(context, List.of("搜索", "检索", "全文", "日志", "推荐")));
            addTechnologyCluster(values, "语言与框架", "Java 后端", related,
                    "Java 是能力入口。Spring Boot、Spring MVC、MyBatis/JPA 属于常见基础生态；Redis、消息队列和 Elasticsearch 属于常见扩展生态，是否需要取决于业务场景。列表中的技术需要结合原文和项目经历逐项核验，不默认视为硬性要求。");
        }
        if (backend && containsIgnoreCase(context, "Python")) {
            addTechnologyCluster(values, "语言与框架", "Python 后端", List.of("Django", "FastAPI", "Flask"),
                    "Python 后端通常需要明确 Web 框架和接口服务形态，建议从项目经历中补充实际使用证据。");
        }
        if (containsAny(context, List.of("高并发", "性能", "分布式", "微服务", "稳定性"))) {
            addTechnologyCluster(values, "基础设施与治理", "高并发 / 分布式场景", List.of("Redis", "消息队列", "限流与降级", "链路追踪"),
                    "场景词比单个框架更能决定面试深度，重点核验容量估算、一致性、故障恢复和可观测性。");
        }
        if (containsAny(context, List.of("搜索", "检索", "全文", "日志", "推荐"))) {
            addTechnologyCluster(values, "数据与搜索", "搜索 / 检索链路", List.of("Elasticsearch", "倒排索引", "分词", "数据同步"),
                    "搜索类场景通常要求解释索引设计、查询性能和数据一致性，不能只停留在会调用 SDK。");
        }
        if (values.isEmpty() && !keywords.isEmpty()) {
            addTechnologyCluster(values, "JD技术线索", "已识别技术方向", keywords.stream().limit(8).toList(),
                    "当前 JD 信息不足以完成生态映射，建议补充岗位职责、业务场景和上线环境。");
        }
        return values.stream().limit(6).toList();
    }

    private List<String> inferHiddenRequirements(String rawText) {
        List<String> values = new ArrayList<>();
        if (containsAny(rawText, List.of("接口", "API", "服务"))) {
            values.add("接口契约、鉴权、幂等、异常处理和兼容性通常是默认考察点。");
        }
        if (containsAny(rawText, List.of("高并发", "性能", "分布式", "微服务", "稳定性"))) {
            values.add("招聘方可能默认候选人能解释容量评估、缓存一致性、限流降级和故障定位。");
        }
        if (containsAny(rawText, List.of("负责", "设计", "架构", "主导"))) {
            values.add("职责动词包含设计或主导，说明面试可能关注方案取舍、技术决策和落地结果，而不只是编码。");
        }
        if (containsAny(rawText, List.of("团队", "协作", "沟通", "跨部门"))) {
            values.add("团队协作要求通常需要用具体协作对象、冲突处理和推进结果来证明。");
        }
        if (values.isEmpty()) {
            values.add("JD 没有写全默认条件，建议从业务场景、交付责任和线上问题反推面试关注点。");
        }
        return values.stream().limit(6).toList();
    }

    private List<String> inferVerificationQuestions(String rawText, List<JdTechnologyCluster> clusters) {
        List<String> values = new ArrayList<>();
        if (containsAny(rawText, List.of("Java", "后端", "服务端"))) {
            values.add("能否说明一次 Java 服务从接口设计、数据访问到上线监控的完整链路？");
        }
        if (containsAny(rawText, List.of("高并发", "性能", "分布式"))) {
            values.add("如果流量突然放大，缓存、消息队列、数据库和降级策略会如何组合？");
        }
        if (containsAny(rawText, List.of("搜索", "检索", "全文", "日志", "推荐"))) {
            values.add("如果使用 Elasticsearch，如何处理索引设计、分词、数据同步和查询性能？");
        }
        if (containsAny(rawText, List.of("接口", "API", "服务"))) {
            values.add("如何保证接口的鉴权、幂等、异常处理和版本兼容？");
        }
        if (clusters.size() > 1) {
            values.add("这些技术栈之间的边界和选型依据是什么，是否有真实项目证据？");
        }
        return values.stream().distinct().limit(6).toList();
    }

    private void addHardRequirement(List<JdHardRequirement> values, String requirement, String type, String evidence, String confidence) {
        if (!hasText(requirement) || values.stream().anyMatch(item -> item.requirement().equalsIgnoreCase(requirement))) {
            return;
        }
        values.add(new JdHardRequirement(compact(requirement), choose(type, "岗位推断"), compact(evidence), choose(confidence, "中")));
    }

    private void addTechnologyCluster(List<JdTechnologyCluster> values, String category, String core, List<String> relatedStack, String reasoning) {
        if (!hasText(core) || values.stream().anyMatch(item -> item.core().equalsIgnoreCase(core))) {
            return;
        }
        values.add(new JdTechnologyCluster(
                choose(category, "技术栈"),
                core,
                safeList(relatedStack).stream().filter(this::hasText).distinct().limit(8).toList(),
                compact(reasoning)
        ));
    }

    private void addIfMissing(List<String> values, String value, boolean condition) {
        if (condition && values.stream().noneMatch(item -> item.equalsIgnoreCase(value))) {
            values.add(value);
        }
    }

    private List<String> extractKeywords(String text) {
        String source = clean(text);
        if (source.isBlank()) {
            return List.of();
        }
        Set<String> keywords = new LinkedHashSet<>();
        for (String candidate : KEYWORD_CANDIDATES) {
            if (containsIgnoreCase(source, candidate)) {
                keywords.add(candidate);
            }
        }
        return List.copyOf(keywords);
    }

    private List<String> extractSentences(String text, List<String> markers) {
        List<String> values = new ArrayList<>();
        for (String sentence : clean(text).split("[。；;\\n]")) {
            String item = sentence.trim();
            if (item.isBlank()) {
                continue;
            }
            boolean matched = markers.stream().anyMatch(item::contains);
            if (matched && values.stream().noneMatch(value -> value.equals(item))) {
                values.add(item);
            }
            if (values.size() >= 6) {
                break;
            }
        }
        return List.copyOf(values);
    }

    private List<JdSkill> parseJdSkills(JsonNode skillsNode) {
        if (!skillsNode.isArray()) {
            return List.of();
        }
        List<JdSkill> skills = new ArrayList<>();
        skillsNode.forEach(item -> {
            String label = clean(item.path("label").asText());
            if (!hasText(label)) {
                label = clean(item.asText());
            }
            if (!hasText(label)) {
                return;
            }
            String priority = choose(clean(item.path("priority").asText()), "相关");
            int percent = item.path("percent").canConvertToInt() ? item.path("percent").asInt() : 70;
            skills.add(new JdSkill(label, priority, clamp(percent, 0, 100)));
        });
        return skills.stream()
                .limit(8)
                .toList();
    }

    private List<String> textList(JsonNode node, int limit) {
        if (!node.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        node.forEach(item -> {
            String value = clean(item.asText());
            if (hasText(value) && values.stream().noneMatch(existing -> existing.equals(value))) {
                values.add(value);
            }
        });
        return values.stream()
                .limit(limit)
                .toList();
    }

    private String summarizeJd(JdAnalysisRequest request, List<String> keywords) {
        String title = clean(request.title());
        String company = clean(request.company());
        List<String> parts = new ArrayList<>();
        if (!company.isBlank()) {
            parts.add(company);
        }
        if (!title.isBlank()) {
            parts.add(title);
        }
        String prefix = parts.isEmpty() ? "该岗位" : String.join(" · ", parts);
        if (keywords.isEmpty()) {
            return prefix + "已读取JD文本，但暂未提取到系统内置关键词，请结合原始JD继续人工核对。";
        }
        return prefix + "重点涉及：" + String.join("、", keywords) + "。";
    }

    private String priorityOf(String text, String keyword) {
        String source = clean(text);
        int index = source.toLowerCase().indexOf(keyword.toLowerCase());
        int from = Math.max(0, index - 12);
        int to = index < 0 ? 0 : Math.min(source.length(), index + keyword.length() + 12);
        String context = index < 0 ? source : source.substring(from, to);
        return context.contains("必须") || context.contains("精通") || context.contains("熟练") || context.contains("要求")
                ? "必须"
                : "相关";
    }

    private int percentOf(String text, String keyword) {
        String priority = priorityOf(text, keyword);
        return "必须".equals(priority) ? 90 : 70;
    }

    private int coverage(List<String> keywords, String text) {
        if (keywords.isEmpty()) {
            return 0;
        }
        long matched = keywords.stream().filter(keyword -> containsIgnoreCase(text, keyword)).count();
        return Math.round((matched * 100.0f) / keywords.size());
    }

    private String resumeText(ResumeDocumentData resume) {
        if (resume == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        builder.append(clean(resume.name())).append(' ')
                .append(clean(resume.title())).append(' ')
                .append(clean(resume.summary())).append(' ')
                .append(String.join(" ", safeList(resume.contacts()))).append(' ')
                .append(String.join(" ", safeList(resume.skills()))).append(' ');
        safeList(resume.projects()).forEach(project -> builder.append(project.name()).append(' ')
                .append(project.role()).append(' ')
                .append(project.period()).append(' ')
                .append(String.join(" ", safeList(project.bullets()))).append(' '));
        safeList(resume.work()).forEach(work -> builder.append(work.company()).append(' ')
                .append(work.role()).append(' ')
                .append(work.period()).append(' ')
                .append(String.join(" ", safeList(work.bullets()))).append(' '));
        if (resume.educations() != null && !resume.educations().isEmpty()) {
            resume.educations().forEach(education -> builder.append(education.school()).append(' ')
                    .append(education.major()).append(' ')
                    .append(education.period()).append(' '));
        } else if (resume.education() != null) {
            builder.append(resume.education().school()).append(' ')
                    .append(resume.education().major()).append(' ')
                    .append(resume.education().period());
        }
        return builder.toString();
    }

    private String reviewTextOf(ResumeArchive archive) {
        if (archive == null) {
            return "";
        }
        String rawText = resumeDataService.getResumeArchiveRawText(archive.id());
        if (hasText(rawText)) {
            return rawText;
        }
        return resumeText(archive.resume());
    }

    private ResumeReview reviewResumeWithAi(ResumeArchive archive, String resumeText) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("resume-review-system.txt");
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "resume-review-user.txt",
                Map.of(
                        "resumeName", safe(archive.name()),
                        "position", safe(archive.position()),
                        "resumeText", compactForPrompt(resumeText, 9000)
                ),
                "简历评分\n" + safe(archive.position()) + "\n" + resumeText,
                4,
                5000
        );
        JsonNode node = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        int score = clamp(node.path("score").canConvertToInt() ? node.path("score").asInt() : 0, 0, 100);
        List<String> strengths = textList(node.path("strengths"), 6);
        List<String> suggestions = textList(node.path("suggestions"), 8);
        List<String> risks = textList(node.path("risks"), 6);
        String headline = choose(node.path("headline").asText(), "已完成简历评分。");
        if (score == 0 && strengths.isEmpty() && suggestions.isEmpty()) {
            throw new IOException("OpenAI response has no usable resume review fields");
        }
        return new ResumeReview("AI模型返回", score, headline, strengths, suggestions, risks);
    }

    private ResumeReview localResumeReview(String resumeText, String source) {
        String text = clean(resumeText);
        int score = 35;
        List<String> strengths = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        List<String> risks = new ArrayList<>();

        if (text.length() >= 800) {
            score += 12;
            strengths.add("简历内容较完整，具备进一步优化的基础。");
        } else if (text.length() >= 350) {
            score += 8;
        } else {
            suggestions.add("简历正文偏短，建议补充项目背景、个人职责、技术方案和结果数据。");
            risks.add("内容量不足会导致筛选系统难以判断能力匹配度。");
        }
        if (text.matches("(?s).*(1[3-9]\\d{9}|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}).*")) {
            score += 10;
            strengths.add("包含联系方式，便于招聘方快速联系。");
        } else {
            suggestions.add("补充手机号或邮箱，确保简历具备完整联系信息。");
        }
        List<String> keywords = extractKeywords(text);
        if (!keywords.isEmpty()) {
            score += Math.min(18, keywords.size() * 3);
            strengths.add("技能关键词覆盖：" + String.join("、", keywords.stream().limit(6).toList()) + "。");
        } else {
            suggestions.add("补充明确的技术栈、工具、业务领域关键词，提升岗位检索命中率。");
        }
        if (containsAny(text, List.of("项目", "系统", "平台", "模块", "接口", "服务"))) {
            score += 12;
            strengths.add("包含项目或系统经历，可支撑能力判断。");
        } else {
            suggestions.add("增加项目经历，并写清“负责内容 + 技术方案 + 结果”。");
        }
        if (text.matches(".*\\d+.*") || text.contains("%")) {
            score += 13;
            strengths.add("出现量化信息，具备结果导向表达。");
        } else {
            suggestions.add("加入量化成果，例如响应时间、并发量、转化率、效率提升或成本下降。");
            risks.add("缺少量化结果时，项目价值容易显得笼统。");
        }
        if (containsAny(text, List.of("本科", "硕士", "博士", "大学", "学院", "教育", "学历"))) {
            score += 8;
        } else {
            suggestions.add("补充教育经历，至少包含学校、专业和学历。");
        }
        if (!containsAny(text, List.of("职责", "负责", "主导", "设计", "实现", "优化"))) {
            suggestions.add("项目描述建议使用动作词开头，突出你的个人贡献。");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("继续按目标岗位微调关键词顺序，把最匹配的技能和项目放到前半页。");
        }
        if (risks.isEmpty()) {
            risks.add("建议针对不同岗位保留不同版本，避免一份简历覆盖所有方向。");
        }
        return new ResumeReview(
                "本地规则返回",
                clamp(score, 0, 100),
                source,
                List.copyOf(strengths.stream().distinct().limit(5).toList()),
                List.copyOf(suggestions.stream().distinct().limit(6).toList()),
                List.copyOf(risks.stream().distinct().limit(4).toList())
        );
    }

    private List<String> mergeKeywords(List<String> first, List<String> second, int limit) {
        List<String> merged = new ArrayList<>();
        safeList(first).forEach(keyword -> addKeyword(merged, keyword));
        safeList(second).forEach(keyword -> addKeyword(merged, keyword));
        return List.copyOf(merged.stream().limit(Math.max(1, limit)).toList());
    }

    private void addKeyword(List<String> values, String value) {
        String keyword = clean(value)
                .replaceAll("[,，。；;\\s]+$", "")
                .replaceAll("^(岗位|职位|方向)[:：\\s]*", "");
        if (!hasText(keyword)) {
            return;
        }
        if (keyword.length() > 28) {
            keyword = keyword.substring(0, 28);
        }
        String finalKeyword = keyword;
        if (values.stream().noneMatch(existing -> existing.equalsIgnoreCase(finalKeyword))) {
            values.add(finalKeyword);
        }
    }

    private String normalizeJobKeyword(String value, String resumeText) {
        String keyword = clean(value)
                .replaceAll("简历$", "")
                .replaceAll("[_\\-—|丨].*$", "")
                .trim();
        if (!hasText(keyword)) {
            return "";
        }
        if (containsAny(keyword, List.of("后端开发", "后端工程师")) && containsAny(resumeText, List.of("Java", "Spring", "MyBatis"))) {
            return "Java后端开发工程师";
        }
        if ("后端开发".equals(keyword) || "后端".equals(keyword)) {
            return "后端开发工程师";
        }
        if ("前端开发".equals(keyword) || "前端".equals(keyword)) {
            return containsAny(resumeText, List.of("Vue", "Vue 3")) ? "Vue前端开发工程师" : "前端开发工程师";
        }
        if (keyword.length() <= 4 && containsAny(keyword, List.of("开发", "工程"))) {
            return "";
        }
        return keyword.contains("工程师") || keyword.contains("开发") || keyword.contains("算法") || keyword.contains("测试")
                ? keyword
                : keyword + "工程师";
    }

    private boolean isSearchEntry(RelatedJob job) {
        return job != null
                && ("岗位搜索入口".equals(job.source()) || safeList(job.tags()).contains("搜索入口"));
    }

    private void addRelatedJob(List<RelatedJob> jobs, Set<String> seenKeys, RelatedJob job, int limit) {
        if (job == null || jobs.size() >= limit) {
            return;
        }
        String key = hasText(job.url()) ? job.url() : job.title() + "|" + job.company();
        if (hasText(key) && seenKeys.add(key)) {
            jobs.add(job);
        }
    }

    private ProfileDiagnosis diagnoseProfileWithAi(PersonalProfile profile) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("profile-diagnosis-system.txt");
        String profileQuery = safe(profile.education()) + "\n" + safe(profile.targetRole()) + "\n"
                + safe(profile.introduction()) + "\n" + projectContext() + "\n" + skillContext();
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "profile-diagnosis-user.txt",
                Map.of(
                        "name", safe(profile.name()),
                        "gender", safe(profile.gender()),
                        "birthDate", safe(profile.birthDate()),
                        "phone", safe(profile.phone()),
                        "email", safe(profile.email()),
                        "education", safe(profile.education()),
                        "introduction", safe(profile.introduction())
                ),
                "个人资料诊断\n" + profileQuery
        );
        JsonNode diagnosis = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        List<String> tips = new ArrayList<>();
        diagnosis.path("tips").forEach(item -> {
            if (hasText(item.asText())) {
                tips.add(item.asText());
            }
        });
        return new ProfileDiagnosis(
                "AI模型返回",
                choose(diagnosis.path("headline").asText(), "AI已完成当前基础档案诊断。"),
                tips.isEmpty() ? localProfileDiagnosis(profile, "AI返回内容为空，已使用本地规则诊断。").tips() : List.copyOf(tips)
        );
    }

    private ProfileIntroduction writeProfileIntroductionWithAi(PersonalProfile profile) throws IOException, InterruptedException {
        String systemPrompt = promptTemplateService.load("profile-introduction-system.txt");
        String educations = educationContext();
        String projects = projectContext();
        String skills = skillContext();
        ResumeRagPromptService.RenderedRagPrompt userPrompt = resumeRagPromptService.render(
                "profile-introduction-user.txt",
                Map.of(
                        "education", safe(profile.education()),
                        "introduction", safe(profile.introduction()),
                        "educations", compactForPrompt(educations, 2400),
                        "projects", compactForPrompt(projects, 3200),
                        "skills", compactForPrompt(skills, 1800)
                ),
                "个人简介撰写\n" + safe(profile.targetRole()) + "\n" + safe(profile.introduction())
                        + "\n" + educations + "\n" + projects + "\n" + skills
        );
        JsonNode generation = callJsonCompletion(systemPrompt, userPrompt, aiRequestTimeoutSeconds);
        String introduction = compactForAnswer(generation.path("introduction").asText(), 360);
        if (!hasText(introduction)) {
            throw new IOException("AI response introduction is empty");
        }
        return new ProfileIntroduction("AI模型返回", introduction);
    }

    private ProfileDiagnosis localProfileDiagnosis(PersonalProfile profile, String headline) {
        List<String> missing = new ArrayList<>();
        addMissing(missing, profile.name(), "姓名");
        addMissing(missing, profile.phone(), "手机号码");
        addMissing(missing, profile.email(), "电子邮箱");
        addMissing(missing, profile.education(), "最高学历");
        addMissing(missing, profile.introduction(), "自我介绍");

        List<String> tips = new ArrayList<>();
        if (!missing.isEmpty()) {
            tips.add("请优先补齐：" + String.join("、", missing) + "。");
        }
        if (!hasText(profile.introduction()) || profile.introduction().length() < 40) {
            tips.add("自我介绍偏短，建议补充年限、核心技术、代表项目和量化结果。");
        }
        if (hasText(profile.introduction()) && !profile.introduction().matches(".*\\d.*")) {
            tips.add("当前介绍缺少量化信息，可加入性能提升、效率提升、用户规模或成本下降等数据。");
        }
        if (tips.isEmpty()) {
            tips.add("基础信息完整度较高，可以继续完善项目经历中的职责和成果。");
            tips.add("生成简历时请填写本次投递职位，系统会围绕该职位突出最相关的技能栈和业务结果。");
            tips.add("建议在后续项目描述中使用“动作 + 方法 + 结果”的表达结构。");
        }
        return new ProfileDiagnosis("本地规则返回", headline, List.copyOf(tips));
    }

    private ProfileIntroduction localProfileIntroduction(PersonalProfile profile, String source) {
        List<String> parts = new ArrayList<>();
        String education = clean(profile.education());
        if (hasText(education) && !education.startsWith("请选择")) {
            parts.add("具备" + education + "学历背景");
        }
        String skills = skillContext();
        if (hasText(skills)) {
            parts.add("熟悉" + skills);
        }
        String projects = projectContext();
        if (hasText(projects)) {
            parts.add("参与过" + projects + "等项目实践");
        }
        String currentIntroduction = clean(profile.introduction());
        if (hasText(currentIntroduction)) {
            parts.add(currentIntroduction);
        }
        String introduction = parts.isEmpty()
                ? "请先补充学历、项目经历或技能特长，再生成更准确的自我介绍。"
                : String.join("，", new LinkedHashSet<>(parts)) + "。";
        return new ProfileIntroduction(source, compactForAnswer(introduction, 360));
    }

    private String educationContext() {
        List<String> values = new ArrayList<>();
        for (EducationExperience education : resumeDataService.getEducations()) {
            String value = String.join(" ",
                    clean(education.school()),
                    clean(education.major()),
                    clean(education.degree()),
                    clean(education.description())
            ).trim();
            if (hasText(value)) {
                values.add(value);
            }
        }
        return String.join("；", values);
    }

    private String projectContext() {
        List<String> values = new ArrayList<>();
        for (ProjectExperience project : resumeDataService.getProjects()) {
            String detail = String.join("、", safeList(project.highlights()));
            String value = String.join(" ", clean(project.name()), clean(project.role()), clean(project.description()), detail).trim();
            if (hasText(value)) {
                values.add(value);
            }
        }
        return String.join("；", values);
    }

    private String skillContext() {
        List<String> values = new ArrayList<>();
        for (SkillGroup group : resumeDataService.getSkillGroups()) {
            for (SkillItem skill : safeList(group.skills())) {
                if (hasText(skill.name())) {
                    values.add(skill.name());
                }
            }
        }
        return String.join("、", new LinkedHashSet<>(values));
    }

    private void addMissing(List<String> missing, String value, String label) {
        if (!hasText(value) || value.startsWith("请选择")) {
            missing.add(label);
        }
    }

    private JsonNode callJsonCompletion(String systemPrompt, String userPrompt, int timeoutSeconds)
            throws IOException, InterruptedException {
        String content = callChatCompletion(systemPrompt, userPrompt, timeoutSeconds, true);
        return parseJsonCompletion(content, timeoutSeconds);
    }

    private JsonNode callJsonCompletion(
            String systemPrompt,
            ResumeRagPromptService.RenderedRagPrompt userPrompt,
            int timeoutSeconds
    ) throws IOException, InterruptedException {
        String content = callChatCompletion(systemPrompt, userPrompt.content(), timeoutSeconds, true, userPrompt.advisor());
        return parseJsonCompletion(content, timeoutSeconds);
    }

    private JsonNode parseJsonCompletion(String content, int timeoutSeconds)
            throws IOException, InterruptedException {
        try {
            return readJsonResponse(content);
        } catch (IOException parseError) {
            log.warn("Spring AI returned invalid structured output, retrying with JSON repair: {}",
                    compact(parseError.getMessage()));
            String repairSystem = promptTemplateService.load("json-repair-system.txt");
            String repairUser = promptTemplateService.render(
                    "json-repair-user.txt",
                    Map.of("invalidResponse", compactForPrompt(content, 18000))
            );
            String repaired = callChatCompletion(repairSystem, repairUser, timeoutSeconds, true);
            return readJsonResponse(repaired);
        }
    }

    private String callChatCompletion(String systemPrompt, String userPrompt, int timeoutSeconds)
            throws IOException, InterruptedException {
        return callChatCompletion(systemPrompt, userPrompt, timeoutSeconds, false);
    }

    private String callChatCompletion(
            String systemPrompt,
            ResumeRagPromptService.RenderedRagPrompt userPrompt,
            int timeoutSeconds
    ) throws IOException, InterruptedException {
        return callChatCompletion(systemPrompt, userPrompt.content(), timeoutSeconds, false, userPrompt.advisor());
    }

    private String callChatCompletion(String systemPrompt, String userPrompt, int timeoutSeconds, boolean jsonOutput)
            throws IOException, InterruptedException {
        return callChatCompletion(systemPrompt, userPrompt, timeoutSeconds, jsonOutput, null);
    }

    private String callChatCompletion(
            String systemPrompt,
            String userPrompt,
            int timeoutSeconds,
            boolean jsonOutput,
            Advisor advisor
    ) throws IOException, InterruptedException {
        long startedAt = System.nanoTime();
        log.info("Spring AI request started: model={}, structured={}, ragAdvisor={}, timeoutSeconds={}, promptChars={}",
                openAiModel, jsonOutput, advisor == null ? "none" : advisor.getName(), timeoutSeconds,
                safe(systemPrompt).length() + safe(userPrompt).length());
        var responseFuture = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            var request = chatClient.prompt()
                    .system(systemPrompt)
                    .user(userPrompt);
            if (advisor != null) {
                request = request.advisors(advisor);
            }
            OpenAiChatOptions.Builder options = OpenAiChatOptions.builder()
                    .maxTokens(openAiMaxTokens);
            if (jsonOutput && jsonResponseFormatEnabled) {
                options.responseFormat(OpenAiChatModel.ResponseFormat.builder()
                        .type(OpenAiChatModel.ResponseFormat.Type.JSON_OBJECT)
                        .build());
            }
            request = request.options(options);
            return request.call().content();
        });
        try {
            String content = responseFuture.get(timeoutSeconds, TimeUnit.SECONDS);
            log.info("Spring AI request returned: elapsedMs={}, responseChars={}",
                    elapsedMillis(startedAt), content == null ? 0 : content.length());
            if (!hasText(content)) {
                throw new IOException("Spring AI response content is empty");
            }
            return content;
        } catch (TimeoutException error) {
            responseFuture.cancel(true);
            IOException timeout = new IOException("AI request timed out after " + timeoutSeconds + " seconds", error);
            log.error("Spring AI request failed: elapsedMs={}, reason={}", elapsedMillis(startedAt), timeout.getMessage(), timeout);
            throw timeout;
        } catch (ExecutionException error) {
            Throwable cause = error.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                log.error("Spring AI request failed: elapsedMs={}, reason={}",
                        elapsedMillis(startedAt), safeErrorMessage(runtimeException), runtimeException);
                throw runtimeException;
            }
            IOException requestFailure = new IOException("Spring AI request failed", cause);
            log.error("Spring AI request failed: elapsedMs={}, reason={}",
                    elapsedMillis(startedAt), requestFailure.getMessage(), requestFailure);
            throw requestFailure;
        } catch (InterruptedException error) {
            responseFuture.cancel(true);
            Thread.currentThread().interrupt();
            log.error("Spring AI request interrupted: elapsedMs={}", elapsedMillis(startedAt), error);
            throw error;
        } catch (IOException error) {
            log.error("Spring AI request failed: elapsedMs={}, reason={}",
                    elapsedMillis(startedAt), safeErrorMessage(error), error);
            throw error;
        }
    }

    private long elapsedMillis(long startedAt) {
        return Duration.ofNanos(Math.max(0, System.nanoTime() - startedAt)).toMillis();
    }

    private String stripJsonFence(String value) {
        String text = safe(value).trim();
        if (text.startsWith("```")) {
            text = text.replaceFirst("^```json\\s*", "").replaceFirst("^```\\s*", "");
            text = text.replaceFirst("\\s*```$", "");
        }
        return text;
    }

    private JsonNode readJsonResponse(String value) throws IOException {
        String json = stripJsonFence(value);
        try {
            return requireJsonObject(json);
        } catch (IOException originalError) {
            String repaired = escapeJsonControlCharacters(json);
            if (repaired.equals(json)) {
                throw originalError;
            }
            try {
                return requireJsonObject(repaired);
            } catch (IOException repairedError) {
                throw new IOException("AI返回JSON无法解析：" + compact(repairedError.getMessage()), repairedError);
            }
        }
    }

    private JsonNode requireJsonObject(String json) throws IOException {
        JsonNode root = objectMapper.readTree(json);
        if (root == null || !root.isObject() || root.isEmpty()) {
            throw new IOException("AI structured response must be a non-empty JSON object");
        }
        return root;
    }

    private String escapeJsonControlCharacters(String json) {
        StringBuilder repaired = new StringBuilder(json.length() + 32);
        boolean inString = false;
        boolean escaped = false;
        for (int index = 0; index < json.length(); index++) {
            char current = json.charAt(index);
            if (!inString) {
                repaired.append(current);
                if (current == '"') {
                    inString = true;
                }
                continue;
            }
            if (escaped) {
                repaired.append(current);
                escaped = false;
                continue;
            }
            if (current == '\\') {
                repaired.append(current);
                escaped = true;
                continue;
            }
            if (current == '"') {
                repaired.append(current);
                inString = false;
                continue;
            }
            if (current < 0x20) {
                switch (current) {
                    case '\n' -> repaired.append("\\n");
                    case '\r' -> repaired.append("\\r");
                    case '\t' -> repaired.append("\\t");
                    default -> repaired.append(String.format("\\u%04x", (int) current));
                }
            } else {
                repaired.append(current);
            }
        }
        return repaired.toString();
    }

    private void spendPoints(String featureCode, String description) {
        pointService.spend(featureCode, description, UUID.randomUUID().toString());
    }

    private String choose(String candidate, String fallback) {
        return hasText(candidate) ? candidate : safe(fallback);
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private <T> List<T> safeList(List<T> values) {
        return values == null ? List.of() : values;
    }

    private String safeErrorMessage(Throwable error) {
        Throwable rootCause = error;
        for (int depth = 0; depth < 8 && rootCause.getCause() != null; depth++) {
            rootCause = rootCause.getCause();
        }
        String rootMessage = rootCause.getMessage();
        if (hasText(rootMessage) && containsIgnoreCase(rootMessage, "timeout")) {
            return "AI底层HTTP请求超时（Spring AI OpenAI客户端读取响应超时）";
        }
        String message = error.getMessage();
        if (!hasText(message)) {
            message = error.getClass().getSimpleName();
        }
        return compact(message)
                .replaceAll("sk-proj-[A-Za-z0-9_-]+", "sk-proj-***")
                .replaceAll("sk-[A-Za-z0-9_-]+", "sk-***");
    }

    private String compact(String value) {
        String text = safe(value).replaceAll("\\s+", " ").trim();
        return text.length() > 220 ? text.substring(0, 220) + "..." : text;
    }

    private String compactForPrompt(String value, int maxLength) {
        String text = safe(value).replaceAll("\\s+", " ").trim();
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    private String compactForAnswer(String value, int maxLength) {
        String text = safe(value).trim();
        return text.length() > maxLength ? text.substring(0, maxLength) + "..." : text;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private boolean containsIgnoreCase(String source, String expected) {
        return clean(source).toLowerCase().contains(clean(expected).toLowerCase());
    }

    private boolean containsAny(String source, List<String> expectedValues) {
        return expectedValues.stream().anyMatch(value -> containsIgnoreCase(source, value));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
