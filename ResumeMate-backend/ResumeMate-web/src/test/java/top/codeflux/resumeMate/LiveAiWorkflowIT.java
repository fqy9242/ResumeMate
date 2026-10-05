package top.codeflux.resumeMate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.domain.AiModels.OptimizeSuggestion;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;
import top.codeflux.resumeMate.service.ResumeAiService;
import top.codeflux.resumeMate.service.NotificationEmailService;
import top.codeflux.resumeMate.service.ResumeGenerationDispatcher;
import top.codeflux.resumeMate.service.ResumeGenerationEvent;
import top.codeflux.resumeMate.service.ResumeGenerationQueue;
import top.codeflux.resumeMate.service.ResumeRagService;
import top.codeflux.resumeMate.service.ResumeReviewDispatcher;
import top.codeflux.resumeMate.service.ResumeReviewEvent;
import top.codeflux.resumeMate.service.ResumeReviewQueue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Explicitly opt in: these tests contact the configured provider and may consume API credits.
@EnabledIfSystemProperty(named = "resumemate.ai.live-test", matches = "true")
@SpringBootTest(properties = {
        "spring.ai.openai.api-key=${BIGO_AI_KEY:}",
        "resumemate.rag.auto-seed=false",
        "resumemate.redis.enabled=false",
        "resumemate.redis.mq.enabled=false",
        "resumemate.upload.type=local",
        "resumemate.jobs.boss.enabled=false"
})
@AutoConfigureMockMvc
@Transactional
@DirtiesContext
@Timeout(1200)
class LiveAiWorkflowIT {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Path UPLOADS = Path.of("target/live-ai-uploads", UUID.randomUUID().toString())
            .toAbsolutePath().normalize();
    private static final String ROLE = "Java 后端开发工程师";
    private static final String JD = "负责 Java 后端 REST API 开发，使用 Spring Boot、MyBatis-Plus、MySQL 和 Redis。"
            + "要求本科计算机相关专业，具备数据库设计、接口测试和团队协作经验，能解释缓存一致性和事务边界。"
            + "消息队列与 Elasticsearch 为加分项，校招不要求正式工作经验。";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ResumeGenerationDispatcher dispatcher;
    @Autowired
    private ResumeRagService rag;
    @Autowired
    private ResumeAiService ai;
    @Autowired
    private ResumeReviewDispatcher reviewDispatcher;
    @MockitoBean
    private NotificationEmailService emails;
    @MockitoBean
    private ResumeGenerationQueue queue;
    @MockitoBean
    private ResumeReviewQueue reviewQueue;
    private String token;
    private String userId;

    @DynamicPropertySource
    static void isolateFiles(DynamicPropertyRegistry registry) {
        registry.add("resumemate.upload.local.root-path", UPLOADS::toString);
    }

    @BeforeEach
    void registerIsolatedAccount() throws Exception {
        assertThat(System.getenv("BIGO_AI_KEY")).as("BIGO_AI_KEY must be inherited by Maven").isNotBlank();
        JsonNode session = publicJson(post("/api/auth/register"), Map.of(
                "username", "live_ai_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                "password", "LiveTestSecret2026"
        ));
        token = session.path("token").asText();
        userId = session.path("userId").asText();
        assertThat(token).isNotBlank();
        assertThat(userId).isNotBlank();
        // A failed generation remains observable without launching a second uncommitted worker.
        when(queue.requeue(any())).thenReturn(true);
        when(reviewQueue.requeue(any())).thenReturn(true);
    }

    @AfterAll
    static void removeIsolatedFiles() throws Exception {
        if (!Files.exists(UPLOADS)) return;
        try (var paths = Files.walk(UPLOADS)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                if (!path.toAbsolutePath().normalize().startsWith(UPLOADS)) {
                    throw new IllegalStateException("Test cleanup path escaped its upload root");
                }
                Files.deleteIfExists(path);
            }
        }
    }

    @Test
    void helpAnswerActuallyUsesPrivateRetrievedKnowledge() throws Exception {
        String marker = "DEMO-CONTACT-CHECK-74";
        CurrentUserContext.setUserId(userId);
        try {
            rag.rememberJobDescription("测试账号分享联系方式确认规则", "测试知识条目",
                    "本测试账号分享简历联系方式前，需要确认的专属短语是 " + marker + "。"
                            + "询问本测试账号分享联系方式的确认短语时，应准确返回这个短语。");
        } finally {
            CurrentUserContext.clear();
        }
        JsonNode answer = json(post("/api/help/assistant"), Map.of(
                "question", "本测试账号分享简历联系方式前，需要确认的专属短语是什么？"
        ));
        assertThat(answer.path("source").asText()).isEqualTo("AI模型返回");
        assertThat(answer.path("ragEnhanced").asBoolean()).isTrue();
        assertThat(answer.path("references").size()).isGreaterThan(0);
        assertThat(answer.path("answer").asText()).contains(marker);
    }

    @Test
    void jdAndResumeMatchUseRealModelRatherThanLocalFallback() throws Exception {
        saveSourceData();
        JsonNode jd = json(post("/api/jd/analyze"), Map.of("rawDescription", JD, "title", ROLE));
        assertThat(jd.path("source").asText()).isEqualTo("AI模型返回");
        assertThat(jd.path("hardRequirements").size()).isGreaterThan(0);
        assertThat(jd.path("technologyClusters").size()).isGreaterThan(0);

        JsonNode preview = json(get("/api/resumes/preview"), null);
        JsonNode archive = json(post("/api/resume-documents"), Map.of(
                "name", "真实模型匹配测试", "position", ROLE, "templateTitle", "技术岗模板", "resume", preview
        ));
        JsonNode match = json(post("/api/match/analyze"), Map.of(
                "targetRole", ROLE, "jdText", JD, "resumeDocumentId", archive.path("id").asText()
        ));
        assertThat(match.path("percentile").asText()).doesNotContain("本地", "未选择", "未提供");
        assertThat(match.path("diagnosis").asText()).isNotBlank().doesNotContain("暂时不可用");
        assertThat(match.path("metrics").size()).isEqualTo(3);
        assertThat(match.path("totalScore").asInt()).isBetween(0, 100);
    }

    @Test
    void profileIntroductionAndDiagnosisUseRealModel() throws Exception {
        saveSourceData();
        JsonNode introduction = json(post("/api/profile/introduction"), Map.of());
        assertThat(introduction.path("source").asText()).isEqualTo("AI模型返回");
        assertThat(introduction.path("introduction").asText()).isNotBlank();
        JsonNode diagnosis = json(post("/api/profile/diagnose"), Map.of());
        assertThat(diagnosis.path("source").asText()).isEqualTo("AI模型返回");
        assertThat(diagnosis.path("tips").size()).isGreaterThan(0);
    }

    @Test
    void skillsProjectOptimizationAndJobPlanningUseRealModel() throws Exception {
        saveSourceData();
        JsonNode previewJson = json(get("/api/resumes/preview"), null);
        ResumeDocumentData preview = JSON.treeToValue(previewJson, ResumeDocumentData.class);
        JsonNode projectJson = json(get("/api/projects"), null).get(0);
        ProjectExperience project = JSON.treeToValue(projectJson, ProjectExperience.class);
        JsonNode archiveJson = json(post("/api/resume-documents"), Map.of(
                "name", "真实模型优化测试", "position", ROLE, "templateTitle", "技术岗模板", "resume", previewJson
        ));
        ResumeArchive archive = JSON.treeToValue(archiveJson, ResumeArchive.class);
        String resumeText = preview.summary() + " " + String.join(" ", preview.skills())
                + " " + JSON.writeValueAsString(preview.projects());
        CurrentUserContext.setUserId(userId);
        try {
            // Call the model paths directly so a local fallback cannot make these checks pass.
            List<SkillItem> skills = ReflectionTestUtils.invokeMethod(ai, "extractSkillsWithAi", ROLE, resumeText);
            assertThat(skills).isNotEmpty();
            assertThat(skills).extracting(SkillItem::name).anyMatch(name -> name.contains("Java"));
            ProjectExperience optimized = ReflectionTestUtils.invokeMethod(ai, "optimizeProjectWithAi", project);
            assertThat(optimized.id()).isEqualTo(project.id());
            assertThat(optimized.responsibilities()).isNotEmpty();
            assertThat(optimized.description()).isNotBlank();
            List<String> keywords = ReflectionTestUtils.invokeMethod(ai, "recommendJobKeywordsWithAi", archive, resumeText);
            assertThat(keywords).hasSizeBetween(1, 5).allMatch(keyword -> !keyword.isBlank());
            List<OptimizeSuggestion> suggestions = ReflectionTestUtils.invokeMethod(ai, "optimizeResumeWithAi",
                    ROLE, resumeText, preview, JD);
            assertThat(suggestions).isNotEmpty();
            List<String> editable = new java.util.ArrayList<>(preview.skills());
            editable.add(preview.summary());
            preview.projects().forEach(item -> editable.addAll(item.bullets()));
            preview.work().forEach(item -> editable.addAll(item.bullets()));
            assertThat(suggestions).allSatisfy(item -> {
                assertThat(item.original()).isIn(editable);
                assertThat(item.optimized()).isNotBlank().isNotEqualTo(item.original());
            });
        } finally {
            CurrentUserContext.clear();
        }
    }

    @Test
    void guidedGenerationFinishesWithReviewedDownloadablePdfAndReusableReview() throws Exception {
        saveSourceData();
        JsonNode guidance = json(post("/api/resumes/generation-guidance"), Map.of(
                "templateTitle", "技术岗模板", "targetRole", ROLE, "deepen", true
        ));
        assertThat(guidance.path("source").asText()).isEqualTo("AI模型返回");
        assertThat(guidance.path("questions").size()).isGreaterThan(0);

        JsonNode task = json(post("/api/resumes/generate"), Map.of(
                "templateTitle", "技术岗模板", "targetRole", ROLE,
                "answers", List.of(Map.of(
                        "questionId", "technical-depth", "question", "你亲自解决过什么问题？",
                        "answer", "我用 Spring Boot 和 MyBatis-Plus 实现课程选课接口，负责设计事务边界，"
                                + "使用 Redis 缓存课程详情，并编写并发选课接口测试。没有实际使用消息队列或 Elasticsearch。"
                ))
        ));
        String taskId = task.path("id").asText();
        assertThat(task.path("status").asText()).isEqualTo("QUEUED");
        ReflectionTestUtils.invokeMethod(dispatcher, "process", new ResumeGenerationEvent(taskId, userId));

        JsonNode completed = json(get("/api/resumes/generation-tasks/" + taskId), null);
        assertThat(completed.path("status").asText()).as("Generation error: %s", completed.path("error").asText())
                .isEqualTo("COMPLETED");
        assertThat(completed.path("progress").asInt()).isEqualTo(100);
        String resumeId = completed.path("resumeId").asText();
        assertThat(resumeId).isNotBlank();
        JsonNode archive = json(get("/api/resume-documents/" + resumeId), null);
        assertThat(archive.path("review").path("source").asText()).isEqualTo("AI模型返回");
        assertThat(archive.path("resume").path("skills").size()).isGreaterThan(0);

        byte[] pdf = mvc.perform(get("/api/resume-documents/" + resumeId + "/download")
                        .header("Authorization", "Bearer " + token).queryParam("inline", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("Spring", "课程选课");
            assertThat(document.getNumberOfPages()).isGreaterThan(0);
        }
        int balance = json(get("/api/points"), null).path("account").path("balance").asInt();
        JsonNode cached = json(post("/api/resume-documents/" + resumeId + "/review"), Map.of());
        assertThat(cached).isEqualTo(archive.path("review"));
        assertThat(json(get("/api/points"), null).path("account").path("balance").asInt()).isEqualTo(balance);
    }

    @Test
    void uploadedPdfIsIndexedAndBackgroundReviewedWithoutBlockingUpload() throws Exception {
        saveSourceData();
        JsonNode preview = json(get("/api/resumes/preview"), null);
        byte[] pdf = mvc.perform(post("/api/resumes/export/pdf").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of(
                                "templateTitle", "技术岗模板", "resume", preview
                        ))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        JsonNode uploaded = json(multipart("/api/resume-documents/upload")
                .file(new MockMultipartFile("file", "live-review.pdf", "application/pdf", pdf))
                .param("position", ROLE), null);
        String id = uploaded.path("id").asText();
        assertThat(uploaded.path("sourceType").asText()).isEqualTo("uploaded");
        assertThat(uploaded.path("review").path("source").asText()).isEqualTo("评分排队中");
        CurrentUserContext.setUserId(userId);
        try {
            assertThat(rag.retrieveContext("课程选课服务 Java Spring Boot 并发选课", 10)).contains("课程选课");
        } finally {
            CurrentUserContext.clear();
        }
        ReflectionTestUtils.invokeMethod(reviewDispatcher, "process", new ResumeReviewEvent(id, userId));
        JsonNode reviewed = json(get("/api/resume-documents/" + id), null);
        assertThat(reviewed.path("review").path("source").asText()).isEqualTo("AI模型返回");
        assertThat(reviewed.path("review").path("score").asInt()).isBetween(0, 100);
        byte[] downloaded = mvc.perform(get("/api/resume-documents/" + id + "/download")
                        .header("Authorization", "Bearer " + token).queryParam("inline", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(downloaded).isEqualTo(pdf);
        int balance = json(get("/api/points"), null).path("account").path("balance").asInt();
        assertThat(json(post("/api/resume-documents/" + id + "/review"), Map.of()))
                .isEqualTo(reviewed.path("review"));
        assertThat(json(get("/api/points"), null).path("account").path("balance").asInt()).isEqualTo(balance);
    }

    private void saveSourceData() throws Exception {
        json(put("/api/profile"), Map.of(
                "name", "演示测试用户", "email", "demo-ai@example.invalid", "targetRole", ROLE,
                "education", "本科",
                "introduction", "在课程项目中使用 Java、Spring Boot、MySQL 和 Redis 开发选课服务。"
        ));
        json(put("/api/profile/education"), List.of(Map.of(
                "school", "华南农业大学", "major", "软件工程", "degree", "本科",
                "startDate", "2023-09", "endDate", "2027-06", "description", "完成数据库与软件工程课程项目"
        )));
        json(post("/api/projects"), Map.of(
                "id", "live-project-" + UUID.randomUUID(), "name", "课程选课服务", "role", "后端开发",
                "period", "2026.03 - 2026.06", "tags", List.of("Java", "Spring Boot", "MyBatis-Plus", "Redis"),
                "description", "负责课程查询与选课接口，设计数据库表和事务边界。",
                "responsibilities", List.of("实现课程查询和选课 REST API", "编写并发选课测试"),
                "highlights", List.of("通过数据库事务和库存条件更新避免超额选课", "缓存课程详情减少重复数据库查询")
        ));
        for (String skill : List.of("Java", "Spring Boot", "MySQL", "Redis")) {
            json(post("/api/skills"), Map.of("category", "后端开发", "name", skill, "level", "熟悉", "percent", 70));
        }
    }

    private JsonNode json(AbstractMockHttpServletRequestBuilder<?> request, Object body) throws Exception {
        return publicJson(request.header("Authorization", "Bearer " + token), body);
    }

    private JsonNode publicJson(AbstractMockHttpServletRequestBuilder<?> request, Object body) throws Exception {
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
        String response = mvc.perform(request).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        JsonNode root = JSON.readTree(response);
        assertThat(root.path("success").asBoolean()).isTrue();
        return root.path("data");
    }
}
