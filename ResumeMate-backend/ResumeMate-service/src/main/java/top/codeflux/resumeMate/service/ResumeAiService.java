package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.AiModels.AdviceStep;
import top.codeflux.resumeMate.domain.AiModels.GenerateResumeRequest;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysis;
import top.codeflux.resumeMate.domain.AiModels.JdAnalysisRequest;
import top.codeflux.resumeMate.domain.AiModels.JdSkill;
import top.codeflux.resumeMate.domain.AiModels.MatchAnalysisRequest;
import top.codeflux.resumeMate.domain.AiModels.MatchReport;
import top.codeflux.resumeMate.domain.AiModels.MatchMetric;
import top.codeflux.resumeMate.domain.AiModels.OptimizationRequest;
import top.codeflux.resumeMate.domain.AiModels.OptimizeSuggestion;
import top.codeflux.resumeMate.domain.AiModels.ProfileDiagnosis;
import top.codeflux.resumeMate.domain.AiModels.ProfileDiagnosisRequest;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ResumeAiService {

    private static final List<String> KEYWORD_CANDIDATES = List.of(
            "Java", "Spring Boot", "Spring Cloud", "MyBatis", "MyBatis-Plus", "Redis", "MySQL",
            "PostgreSQL", "MongoDB", "RabbitMQ", "Kafka", "Docker", "Kubernetes", "Linux",
            "Vue", "Vue 3", "React", "TypeScript", "JavaScript", "Node.js", "Next.js", "Vite",
            "Webpack", "性能优化", "工程化", "微前端", "前端架构", "后端开发", "接口设计",
            "系统设计", "高并发", "分布式", "数据分析", "Python", "机器学习", "大模型", "AI"
    );

    private final ResumeDataService resumeDataService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String openAiBaseUrl;
    private final String openAiApiKey;
    private final String openAiModel;

    public ResumeAiService(
            ResumeDataService resumeDataService,
            @Value("${spring.ai.openai.base-url:https://api.openai.com}") String openAiBaseUrl,
            @Value("${spring.ai.openai.api-key:}") String openAiApiKey,
            @Value("${spring.ai.openai.chat.model:gpt-5-mini}") String openAiModel
    ) {
        this.resumeDataService = resumeDataService;
        this.objectMapper = new ObjectMapper();
        this.openAiBaseUrl = openAiBaseUrl;
        this.openAiApiKey = openAiApiKey;
        this.openAiModel = openAiModel;
        HttpClient.Builder httpClientBuilder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20));
        proxySelectorFromEnvironment().ifPresent(httpClientBuilder::proxy);
        this.httpClient = httpClientBuilder.build();
    }

    public JdAnalysis analyzeJd(JdAnalysisRequest request) {
        String rawText = request == null ? "" : clean(request.rawDescription());
        if (rawText.isBlank()) {
            return emptyJdAnalysis();
        }
        return localJdAnalysis(request);
    }

    public JdAnalysis getSampleJdAnalysis() {
        return emptyJdAnalysis();
    }

    public MatchReport getMatchReport() {
        return analyzeMatch(new MatchAnalysisRequest("", ""));
    }

    public MatchReport analyzeMatch(MatchAnalysisRequest request) {
        String jdText = clean(request == null ? "" : request.jdText());
        String targetRole = clean(request == null ? "" : request.targetRole());
        ResumeDocumentData resume = resumeDataService.buildResumeFromCurrentData(targetRole);
        if (jdText.isBlank()) {
            return new MatchReport(
                    0,
                    "未提供JD",
                    List.of(
                            new MatchMetric("技能匹配度", 0, "code", "cyan"),
                            new MatchMetric("项目匹配度", 0, "folder", "blue"),
                            new MatchMetric("关键词覆盖率", 0, "file-search", "orange")
                    ),
                    List.of(),
                    "请先在岗位 JD 分析中粘贴真实岗位描述，系统才能计算匹配度。",
                    List.of(new AdviceStep("补充目标JD", "粘贴岗位职责和任职要求后，匹配结果会基于你的真实档案、技能和项目经历重新计算。"))
            );
        }

        List<String> jdKeywords = extractKeywords(jdText + " " + targetRole);
        String resumeText = resumeText(resume);
        String skillsText = String.join(" ", resume.skills());
        String projectsText = resume.projects().stream()
                .map(project -> project.name() + " " + project.role() + " " + String.join(" ", project.bullets()))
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
        if (resume.projects().isEmpty()) {
            adviceSteps.add(new AdviceStep("补充项目经历", "当前未维护项目经历，匹配计算缺少项目贡献和成果依据。"));
        }
        if (resume.skills().isEmpty()) {
            adviceSteps.add(new AdviceStep("补充技能信息", "当前未维护技能信息，技能匹配度只能按 0 分计算。"));
        }

        return new MatchReport(
                totalScore,
                "基于当前JD和简历内容计算",
                List.of(
                        new MatchMetric("技能匹配度", skillScore, "code", "cyan"),
                        new MatchMetric("项目匹配度", projectScore, "folder", "blue"),
                        new MatchMetric("关键词覆盖率", keywordScore, "file-search", "orange")
                ),
                missingSkills,
                "已根据真实JD关键词与当前已保存的个人信息、技能、项目经历计算匹配度。",
                List.copyOf(adviceSteps)
        );
    }

    public List<OptimizeSuggestion> getOptimizeSuggestions() {
        return optimizeResume(new OptimizationRequest(""));
    }

    public List<OptimizeSuggestion> optimizeResume(OptimizationRequest request) {
        return List.of();
    }

    public ProfileDiagnosis diagnoseProfile(ProfileDiagnosisRequest request) {
        PersonalProfile profile = request == null || request.profile() == null
                ? resumeDataService.getProfile()
                : request.profile();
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
        return localProfileDiagnosis(profile, "未配置OPENAI_API_KEY，当前为本地规则诊断。");
    }

    public ResumeDocumentData generateResume(GenerateResumeRequest request) {
        String targetRole = clean(request == null ? "" : request.targetRole());
        String templateTitle = clean(request == null ? "" : request.templateTitle());
        ResumeDocumentData resume = resumeDataService.buildResumeFromCurrentData(targetRole);
        ResumeDocumentData saved = resumeDataService.saveGeneratedResume(resume);
        resumeDataService.archiveGeneratedResume(saved, templateTitle, targetRole);
        return saved;
    }

    private JdAnalysis localJdAnalysis(JdAnalysisRequest request) {
        String rawText = clean(request.rawDescription());
        List<String> keywords = extractKeywords(rawText);
        return new JdAnalysis(
                summarizeJd(request, keywords),
                keywords,
                keywords.stream()
                        .limit(8)
                        .map(keyword -> new JdSkill(keyword, priorityOf(rawText, keyword), percentOf(rawText, keyword)))
                        .toList(),
                extractSentences(rawText, List.of("经验", "年", "学历", "本科", "硕士", "职责", "要求")),
                extractSentences(rawText, List.of("加分", "优先", "熟悉", "了解", "最佳"))
        );
    }

    private JdAnalysis emptyJdAnalysis() {
        return new JdAnalysis("", List.of(), List.of(), List.of(), List.of());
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
        StringBuilder builder = new StringBuilder();
        builder.append(clean(resume.name())).append(' ')
                .append(clean(resume.title())).append(' ')
                .append(clean(resume.summary())).append(' ')
                .append(String.join(" ", resume.contacts())).append(' ')
                .append(String.join(" ", resume.skills())).append(' ');
        resume.projects().forEach(project -> builder.append(project.name()).append(' ')
                .append(project.role()).append(' ')
                .append(project.period()).append(' ')
                .append(String.join(" ", project.bullets())).append(' '));
        if (resume.education() != null) {
            builder.append(resume.education().school()).append(' ')
                    .append(resume.education().major()).append(' ')
                    .append(resume.education().period());
        }
        return builder.toString();
    }

    private ProfileDiagnosis diagnoseProfileWithAi(PersonalProfile profile) throws IOException, InterruptedException {
        String prompt = """
                你是资深中文简历顾问。请诊断用户当前填写的基础档案是否适合生成简历。
                只返回JSON，不要返回Markdown。格式：
                {"headline":"一句话总体判断","tips":["建议1","建议2","建议3"]}
                要求：
                1. 建议必须具体指向用户已填写或缺失的字段。
                2. 不要编造不存在的经历。
                3. 至少给3条、最多4条建议。

                当前档案：
                姓名：%s
                性别：%s
                出生日期：%s
                手机：%s
                邮箱：%s
                学历：%s
                自我介绍：%s
                """.formatted(
                safe(profile.name()),
                safe(profile.gender()),
                safe(profile.birthDate()),
                safe(profile.phone()),
                safe(profile.email()),
                safe(profile.education()),
                safe(profile.introduction())
        );
        Map<String, Object> payload = Map.of(
                "model", openAiModel,
                "messages", List.of(
                        Map.of("role", "system", "content", "你只输出可解析的JSON对象。"),
                        Map.of("role", "user", "content", prompt)
                )
        );
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(chatCompletionsUrl()))
                .timeout(Duration.ofSeconds(45))
                .header("Authorization", "Bearer " + openAiApiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();
        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("OpenAI request failed: HTTP " + response.statusCode() + " " + compact(response.body()));
        }
        String content = objectMapper.readTree(response.body())
                .path("choices")
                .path(0)
                .path("message")
                .path("content")
                .asText();
        JsonNode diagnosis = objectMapper.readTree(stripJsonFence(content));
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

    private void addMissing(List<String> missing, String value, String label) {
        if (!hasText(value) || value.startsWith("请选择")) {
            missing.add(label);
        }
    }

    private String chatCompletionsUrl() {
        String base = openAiBaseUrl.endsWith("/") ? openAiBaseUrl.substring(0, openAiBaseUrl.length() - 1) : openAiBaseUrl;
        return base.endsWith("/v1") ? base + "/chat/completions" : base + "/v1/chat/completions";
    }

    private java.util.Optional<ProxySelector> proxySelectorFromEnvironment() {
        String proxy = firstPresent(
                System.getenv("HTTPS_PROXY"),
                System.getenv("https_proxy"),
                System.getenv("HTTP_PROXY"),
                System.getenv("http_proxy")
        );
        if (!hasText(proxy)) {
            return java.util.Optional.empty();
        }
        try {
            URI proxyUri = URI.create(proxy.contains("://") ? proxy : "http://" + proxy);
            int port = proxyUri.getPort() > 0 ? proxyUri.getPort() : 80;
            return java.util.Optional.of(ProxySelector.of(new InetSocketAddress(proxyUri.getHost(), port)));
        } catch (IllegalArgumentException error) {
            return java.util.Optional.empty();
        }
    }

    private String firstPresent(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private String stripJsonFence(String value) {
        String text = safe(value).trim();
        if (text.startsWith("```")) {
            text = text.replaceFirst("^```json\\s*", "").replaceFirst("^```\\s*", "");
            text = text.replaceFirst("\\s*```$", "");
        }
        return text;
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

    private String safeErrorMessage(Throwable error) {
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

    private boolean containsIgnoreCase(String source, String expected) {
        return clean(source).toLowerCase().contains(clean(expected).toLowerCase());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
