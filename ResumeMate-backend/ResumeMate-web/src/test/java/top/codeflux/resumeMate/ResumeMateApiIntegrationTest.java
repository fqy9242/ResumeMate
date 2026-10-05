package top.codeflux.resumeMate;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasSize;

@SpringBootTest(properties = {
        "resumemate.upload.type=local",
        "resumemate.upload.local.root-path=target/test-uploads",
        "resumemate.jobs.boss.enabled=false",
        "resumemate.redis.enabled=false",
        "resumemate.redis.mq.enabled=false",
        "spring.ai.openai.api-key="
})
@AutoConfigureMockMvc
@Transactional
class ResumeMateApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private String authToken;

    @Test
    void invalidGenerationRequestDoesNotChargePointsOrCreateTask() throws Exception {
        String initial = perform(get("/api/points")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int balance = objectMapper.readTree(initial).path("data").path("account").path("balance").asInt();
        perform(post("/api/resumes/generate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetRole\":\" \"}"))
                .andExpect(status().isBadRequest());
        perform(get("/api/points")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.account.balance").value(balance));
        perform(get("/api/resumes/generation-tasks")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void generationTaskCanOnlyBeReadByItsOwner() throws Exception {
        String response = perform(post("/api/resumes/generate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateTitle\":\"技术岗模板\",\"targetRole\":\"Java工程师\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(response).path("data").path("id").asText();
        perform(get("/api/resumes/generation-tasks/{id}", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("QUEUED"));
        String otherToken = registerToken("other_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        mockMvc.perform(get("/api/resumes/generation-tasks/{id}", id).with(bearer(otherToken)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/resumes/generation-tasks").with(bearer(otherToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void optimizationCannotReadAnotherUsersArchiveOrChargeForTheDeniedRequest() throws Exception {
        String created = perform(post("/api/resume-documents").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Owner resume","position":"Java developer","templateTitle":"技术岗模板",
                                 "resume":{"name":"Owner","summary":"Private project experience","skills":["Java"]}}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(created).path("data").path("id").asText();
        String otherToken = registerToken("opt_other_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        String points = mockMvc.perform(get("/api/points").with(bearer(otherToken)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int balance = objectMapper.readTree(points).path("data").path("account").path("balance").asInt();

        mockMvc.perform(post("/api/optimize").with(bearer(otherToken)).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "targetRole", "Java developer", "resumeDocumentId", id, "jdText", "Java service development"
                        ))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/points").with(bearer(otherToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.account.balance").value(balance));
    }

    @Test
    void scannedPdfCanBeUploadedPrivatelyButPublicPreviewFailsClosed() throws Exception {
        byte[] pdf;
        try (PDDocument document = new PDDocument(); var bytes = new java.io.ByteArrayOutputStream()) {
            var page = new org.apache.pdfbox.pdmodel.PDPage();
            document.addPage(page);
            try (var content = new org.apache.pdfbox.pdmodel.PDPageContentStream(document, page)) {
                content.addRect(50, 700, 180, 30);
                content.fill();
            }
            document.save(bytes);
            pdf = bytes.toByteArray();
        }
        String body = perform(multipart("/api/resume-documents/upload")
                        .file(new MockMultipartFile("file", "scanned.pdf", "application/pdf", pdf))
                        .param("position", "Java工程师"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(body).path("data").path("id").asText();
        byte[] privatePreview = perform(get("/api/resume-documents/{id}/download", id).queryParam("inline", "true"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(privatePreview).isEqualTo(pdf);
        perform(post("/api/resume-documents/{id}/share", id)).andExpect(status().isOk());
        mockMvc.perform(get("/api/public/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Cache-Control", "private, no-store"));
        mockMvc.perform(get("/api/public/resume-documents/{id}/download", id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("文字层")));
        mockMvc.perform(get("/api/public/resume-documents/{id}/thumbnail", id))
                .andExpect(status().isBadRequest());
    }

    private ResultActions perform(MockHttpServletRequestBuilder requestBuilder) throws Exception {
        return mockMvc.perform(requestBuilder.with(auth()));
    }

    private ResultActions perform(MockMultipartHttpServletRequestBuilder requestBuilder) throws Exception {
        return mockMvc.perform(requestBuilder.with(auth()));
    }

    private RequestPostProcessor auth() throws Exception {
        if (authToken == null) {
            authToken = registerToken("api_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        }
        return request -> {
            request.addHeader("Authorization", "Bearer " + authToken);
            return request;
        };
    }

    private String registerToken(String username) throws Exception {
        String responseBody = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "secret123"
                                }
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(responseBody).path("data").path("token").asText();
    }

    private RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }

    @Test
    void communityAndPublicMetadataDoNotBypassContactApproval() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String owner = registerToken("privacy_owner_" + suffix);
        String viewer = registerToken("privacy_viewer_" + suffix);
        String created = mockMvc.perform(post("/api/resume-documents").with(bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"李明的简历","templateTitle":"简洁模板","position":"Java后端开发",
                                 "resume":{"name":"李明","title":"Java后端开发","contacts":["13843216789","li.ming@example.test"],
                                 "summary":"李明，联系 li.ming@example.test，具备后端项目经验。","skills":["Java"]}}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(created).path("data").path("id").asText();
        mockMvc.perform(post("/api/resume-documents/" + id + "/share").with(bearer(owner)))
                .andExpect(status().isOk());

        String community = mockMvc.perform(get("/api/community/resumes/" + id).with(bearer(viewer)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(community).doesNotContain("13843216789", "li.ming@example.test", "李明");
        assertThat(objectMapper.readTree(community).path("data").path("fileUrl").asText()).isEmpty();

        String publicMetadata = mockMvc.perform(get("/api/public/resume-documents/" + id))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(publicMetadata).doesNotContain("13843216789", "li.ming@example.test", "李明");
        assertThat(objectMapper.readTree(publicMetadata).path("data").path("storageKey").asText()).isEmpty();
        assertThat(objectMapper.readTree(publicMetadata).path("data").path("fileUrl").asText()).isEmpty();
    }

    @Test
    void dashboardReturnsStatsAndQuickActions() throws Exception {
        perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.stats[0].label").value("简历生成次数"))
                .andExpect(jsonPath("$.data.quickActions[?(@.route == 'personal')]").exists());
    }

    @Test
    void dashboardAnalyticsExposesCompleteFilterAndChartDimensions() throws Exception {
        perform(get("/api/dashboard/analytics")
                        .param("from", "2026-01-01")
                        .param("to", "2026-10-03")
                        .param("status", "ALL")
                        .param("department", "ALL")
                        .param("source", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.period.from").value("2026-01-01"))
                .andExpect(jsonPath("$.data.period.to").value("2026-10-03"))
                .andExpect(jsonPath("$.data.filters.statuses.length()").value(5))
                .andExpect(jsonPath("$.data.filters.departments.length()").value(6))
                .andExpect(jsonPath("$.data.filters.sources.length()").value(3))
                .andExpect(jsonPath("$.data.metrics.length()").value(4))
                .andExpect(jsonPath("$.data.taskStatuses.length()").value(4))
                .andExpect(jsonPath("$.data.departments.length()").value(5))
                .andExpect(jsonPath("$.data.sources.length()").value(2))
                .andExpect(jsonPath("$.data.scoreBands.length()").value(6));
    }

    @Test
    void apiReturnsStructuredErrorForMissingResume() throws Exception {
        perform(get("/api/resume-documents/resume-does-not-exist"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("简历不存在: resume-does-not-exist"));
    }

    @Test
    void userOwnedDataIsIsolatedBetweenAccounts() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String tokenA = registerToken("owner_a_" + suffix);
        String tokenB = registerToken("owner_b_" + suffix);

        mockMvc.perform(post("/api/projects")
                        .with(bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "project-owned-%s",
                                  "name": "用户A项目",
                                  "role": "后端开发",
                                  "period": "2026.01 - 2026.02",
                                  "tags": ["Java"],
                                  "description": "仅用户A可见",
                                  "responsibilities": [],
                                  "highlights": []
                                }
                                """.formatted(suffix)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/projects").with(bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'project-owned-%s')]".formatted(suffix)).exists());

        mockMvc.perform(get("/api/projects").with(bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'project-owned-%s')]".formatted(suffix)).doesNotExist());

        mockMvc.perform(get("/api/resume-documents").with(bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void referenceDataEndpointsReturnContentForFrontendPages() throws Exception {
        perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        perform(get("/api/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        perform(get("/api/resumes/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].active").value(true));

        perform(get("/api/resumes/preview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    void aiWorkflowEndpointsReturnStructuredResults() throws Exception {
        perform(post("/api/jd/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rawDescription": "负责前端架构设计、React/Vue 开发、性能优化和团队协作"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.keywords[?(@ == 'React')]").exists())
                .andExpect(jsonPath("$.data.hardRequirements.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.data.technologyClusters.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.data.hiddenRequirements.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.data.verificationQuestions.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        perform(post("/api/jd/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Java 后端开发工程师",
                                  "rawDescription": "熟悉 Java、Python、Go 等语言的后端开发，负责接口设计和系统交付。"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hardRequirements[?(@.type == '岗位推断')]").exists())
                .andExpect(jsonPath("$.data.technologyClusters[?(@.core == 'Java 后端')].relatedStack[?(@ == 'Spring Boot')]").exists())
                .andExpect(jsonPath("$.data.technologyClusters[?(@.core == 'Java 后端')].relatedStack[?(@ == 'Elasticsearch（场景扩展）')]").exists());

        perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "测试用户",
                                  "education": "本科",
                                  "introduction": "熟悉 Java 和 Spring Boot，参与过后端服务开发。"
                                }
                                """))
                .andExpect(status().isOk());

        perform(post("/api/profile/introduction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "profile": {
                                    "name": "测试用户",
                                    "education": "本科",
                                    "introduction": "熟悉 Java 和 Spring Boot，参与过后端服务开发。"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.introduction").isNotEmpty());

        perform(post("/api/skills/extract")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetRole": "Java 后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.name == 'Java')]").exists());

        perform(post("/api/resumes/generation-guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "targetRole": "后端开发工程师",
                                  "answers": []
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("QUESTIONS"))
                .andExpect(jsonPath("$.data.questions.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        perform(post("/api/resumes/generation-guidance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "targetRole": "后端开发工程师",
                                  "answers": [
                                    {"questionId": "project-evidence", "question": "项目经历", "answer": "我负责设计接口并完成上线。"},
                                    {"questionId": "strength-proof", "question": "个人优势", "answer": "我擅长拆解问题并推动任务完成。"},
                                    {"questionId": "technical-depth", "question": "技能证据", "answer": "我在项目中真实使用过 Java 和 Spring Boot。"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READY"));

        perform(post("/api/resumes/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "targetRole": "后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(org.hamcrest.Matchers.startsWith("generation-")))
                .andExpect(jsonPath("$.data.status").value("QUEUED"))
                .andExpect(jsonPath("$.data.progress").value(0))
                .andExpect(jsonPath("$.data.templateTitle").value("技术岗模板"))
                .andExpect(jsonPath("$.data.targetRole").value("后端开发工程师"));
    }

    @Test
    void helpAssistantUsesRagKnowledgeBase() throws Exception {
        perform(post("/api/help/assistant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "上传简历分享会泄露手机号吗？"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ragEnhanced").value(true))
                .andExpect(jsonPath("$.data.answer").value(org.hamcrest.Matchers.containsString("上传")))
                .andExpect(jsonPath("$.data.references.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void profileCanBeLoadedAndSaved() throws Exception {
        perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "张三",
                                  "phone": "13800000001",
                                  "email": "zhangsan@example.com",
                                  "targetRole": "Java 后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("张三"));
    }

    @Test
    void profileAvatarCanBeUploadedWithoutReplacingResumePhoto() throws Exception {
        MockMultipartFile resumePhoto = new MockMultipartFile(
                "file",
                "resume-photo.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[]{1, 2, 3}
        );
        perform(multipart("/api/profile/photo").file(resumePhoto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.photoStorageKey").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.emptyString())))
                .andExpect(jsonPath("$.data.avatarStorageKey").value(""));

        MockMultipartFile avatar = new MockMultipartFile(
                "file",
                "avatar.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[]{4, 5, 6}
        );
        perform(multipart("/api/profile/avatar").file(avatar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarStorageKey").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.emptyString())))
                .andExpect(jsonPath("$.data.photoStorageKey").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.emptyString())));

        MockHttpServletResponse response = perform(get("/api/profile/avatar"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        assertThat(response.getContentType()).isEqualTo(MediaType.IMAGE_PNG_VALUE);
        assertThat(response.getContentAsByteArray()).containsExactly((byte) 4, (byte) 5, (byte) 6);
    }

    @Test
    void generatedResumeUsesSavedProfileProjectAndSkills() throws Exception {
        perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "王小明",
                                  "phone": "13900000002",
                                  "email": "wangxm@example.com",
                                  "education": "本科",
                                  "school": "南京大学",
                                  "major": "软件工程",
                                  "targetRole": "Java 后端开发工程师",
                                  "introduction": "具备 Spring Boot 和企业级系统交付经验。"
                                }
                                """))
                .andExpect(status().isOk());

        perform(put("/api/profile/education")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {
                                    "id": "education-undergraduate",
                                    "school": "南京大学",
                                    "major": "软件工程",
                                    "degree": "本科",
                                    "startDate": "2022.09",
                                    "endDate": "2026.06",
                                    "description": "主修软件工程与数据库系统。"
                                  },
                                  {
                                    "id": "education-minor",
                                    "school": "南京大学",
                                    "major": "人工智能辅修",
                                    "degree": "辅修",
                                    "startDate": "2024.09",
                                    "endDate": "2026.06",
                                    "description": "补充机器学习与自然语言处理课程。"
                                  }
                                ]
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "project-generate",
                                  "name": "智能就业平台",
                                  "role": "后端负责人",
                                  "period": "2026.01 - 2026.05",
                                  "tags": ["Spring Boot", "Redis"],
                                  "description": "支撑学生简历投递与岗位匹配。",
                                  "responsibilities": ["设计岗位匹配接口"],
                                  "highlights": ["匹配接口响应时间稳定在 100ms 内"]
                                }
                                """))
                .andExpect(status().isOk());

        perform(post("/api/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category": "后端开发",
                                  "name": "Spring AI",
                                  "level": "熟练",
                                  "percent": 82
                                }
                                """))
                .andExpect(status().isOk());

        perform(post("/api/resumes/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "targetRole": "Java 后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(org.hamcrest.Matchers.startsWith("generation-")))
                .andExpect(jsonPath("$.data.status").value("QUEUED"))
                .andExpect(jsonPath("$.data.templateTitle").value("技术岗模板"))
                .andExpect(jsonPath("$.data.targetRole").value("Java 后端开发工程师"));

        perform(delete("/api/projects/project-generate"))
                .andExpect(status().isOk());
    }

    @Test
    void resumeCanBeExportedAsCopyablePdfWithoutBrowserPrint() throws Exception {
        MockHttpServletResponse response = perform(post("/api/resumes/export/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "resume": {
                                    "name": "测试用户",
                                    "title": "后端开发工程师",
                                    "contacts": ["test@example.com", "13800000000"],
                                    "summary": "具备后端接口设计和项目交付经验。",
                                    "skills": ["Vue 3", "Spring Boot"],
                                    "projects": [
                                      {
                                        "name": "智能简历系统",
                                        "role": "核心开发",
                                        "period": "2026.01 - 至今",
                                        "bullets": ["设计并实现后端 PDF 导出，确保文字可复制。"]
                                      }
                                    ],
                                    "work": [],
                                    "education": {
                                      "school": "测试大学",
                                      "major": "软件工程",
                                      "period": "2014.09 - 2018.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();

        byte[] pdf = response.getContentAsByteArray();
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PDF_VALUE);
        assertThat(response.getHeader("Content-Disposition")).contains("attachment");
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");

        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("测试用户");
            assertThat(text).contains("后端 PDF 导出");
            assertThat(text).doesNotContain("file://");
            assertThat(text).doesNotContain("resume.html");
        }
    }

    @Test
    void resumeArchiveCanBeCreatedUpdatedDownloadedAndDeleted() throws Exception {
        String responseBody = perform(post("/api/resume-documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "测试简历归档",
                                  "position": "后端开发工程师",
                                  "templateTitle": "简洁模板",
                                  "resume": {
                                    "name": "测试用户",
                                    "title": "后端开发工程师",
                                    "contacts": ["test@example.com"],
                                    "summary": "具备后端项目交付经验。",
                                    "skills": ["Java", "Spring Boot"],
                                    "projects": [],
                                    "work": [],
                                    "education": {
                                      "school": "测试大学",
                                      "major": "软件工程",
                                      "period": "2022.09 - 2026.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.position").value("后端开发工程师"))
                .andExpect(jsonPath("$.data.storageType").value("local"))
                .andExpect(jsonPath("$.data.publicVisible").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String id = objectMapper.readTree(responseBody).path("data").path("id").asText();
        Path storedThumbnail = Path.of("target/test-uploads", id, "thumbnail.png");
        assertThat(Files.exists(storedThumbnail)).isTrue();

        perform(get("/api/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("测试简历归档"));

        perform(get("/api/resume-documents/{id}/related-jobs", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.source").value("本地岗位推荐搜索入口"))
                .andExpect(jsonPath("$.data.keyword").value(org.hamcrest.Matchers.containsString("Java后端开发工程师")))
                .andExpect(jsonPath("$.data.searchUrl").value(org.hamcrest.Matchers.containsString("zhipin.com")))
                .andExpect(jsonPath("$.data.jobs.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$.data.jobs[0].tags").value(org.hamcrest.Matchers.hasItem("搜索入口")));

        perform(get("/api/resume-documents/{id}/related-jobs", id)
                        .queryParam("page", "2")
                        .queryParam("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message").value(org.hamcrest.Matchers.containsString("第 2 页")))
                .andExpect(jsonPath("$.data.jobs.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        perform(post("/api/match/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "resumeDocumentId": "%s",
                                  "targetRole": "Java 后端工程师",
                                  "jdText": "负责 Java、Spring Boot、Redis 后端系统开发和接口设计"
                                }
                                """.formatted(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.metrics[?(@.label == '技能匹配度')]").exists())
                .andExpect(jsonPath("$.data.diagnosis").value(org.hamcrest.Matchers.containsString("测试简历归档")));

        perform(post("/api/resume-documents/{id}/share", id)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value("http://localhost:5173/share/resumes/" + id))
                .andExpect(jsonPath("$.data.qrCodeImage").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));

        perform(post("/api/resume-documents/{id}/share", id)
                        .header("Origin", "https://evil.example"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.startsWith("https://evil.example"))));

        perform(get("/api/public/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicVisible").value(true))
                .andExpect(jsonPath("$.data.viewCount").value(1));

        MockHttpServletResponse publicDownload = mockMvc.perform(get("/api/public/resume-documents/{id}/download", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        assertThat(new String(publicDownload.getContentAsByteArray(), 0, 4)).isEqualTo("%PDF");

        MockHttpServletResponse thumbnail = mockMvc.perform(get("/api/public/resume-documents/{id}/thumbnail", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        byte[] thumbnailBytes = thumbnail.getContentAsByteArray();
        assertThat(thumbnail.getContentType()).isEqualTo(MediaType.IMAGE_PNG_VALUE);
        assertThat(thumbnailBytes).hasSizeGreaterThan(8);
        assertThat(thumbnailBytes[0]).isEqualTo((byte) 0x89);
        assertThat(thumbnailBytes[1]).isEqualTo((byte) 'P');
        assertThat(thumbnailBytes[2]).isEqualTo((byte) 'N');
        assertThat(thumbnailBytes[3]).isEqualTo((byte) 'G');

        perform(get("/api/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(2));

        perform(put("/api/resume-documents/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "测试简历归档-修改",
                                  "position": "Java 后端工程师",
                                  "templateTitle": "简洁模板",
                                  "resume": {
                                    "name": "测试用户",
                                    "title": "Java 后端工程师",
                                    "contacts": ["test@example.com"],
                                    "summary": "具备后端项目交付经验。",
                                    "skills": ["Java", "Spring Boot"],
                                    "projects": [],
                                    "work": [],
                                    "education": {
                                      "school": "测试大学",
                                      "major": "软件工程",
                                      "period": "2022.09 - 2026.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.position").value("Java 后端工程师"));

        MockHttpServletResponse download = perform(get("/api/resume-documents/{id}/download", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        assertThat(new String(download.getContentAsByteArray(), 0, 4)).isEqualTo("%PDF");

        perform(delete("/api/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        perform(get("/api/resume-documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')]").doesNotExist());
    }

    @Test
    void communityAllowsOtherUsersToInteractWithPublicResumes() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String ownerUsername = "community_owner_" + suffix;
        String viewerUsername = "community_viewer_" + suffix;
        String ownerToken = registerToken(ownerUsername);
        String viewerToken = registerToken(viewerUsername);

        String responseBody = mockMvc.perform(post("/api/resume-documents")
                        .with(bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "社区公开简历",
                                  "position": "Java 后端开发工程师",
                                  "templateTitle": "简洁模板",
                                  "resume": {
                                    "name": "社区用户",
                                    "title": "Java 后端开发工程师",
                                    "contacts": ["community@example.com"],
                                    "summary": "具备 Spring Boot、Redis 和高并发接口经验。",
                                    "skills": ["Java", "Spring Boot", "Redis"],
                                    "projects": [],
                                    "work": [],
                                    "education": {
                                      "school": "测试大学",
                                      "major": "软件工程",
                                      "period": "2022.09 - 2026.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = objectMapper.readTree(responseBody).path("data").path("id").asText();

        mockMvc.perform(post("/api/resume-documents/{id}/share", id)
                        .with(bearer(ownerToken))
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value("http://localhost:5173/share/resumes/" + id));

        mockMvc.perform(get("/api/community/resumes")
                        .with(bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')]").doesNotExist());

        mockMvc.perform(get("/api/community/resumes")
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')]").exists())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')].ownerName").value(ownerUsername));

        mockMvc.perform(post("/api/community/resumes/{id}/like", id)
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked").value(true))
                .andExpect(jsonPath("$.data.likeCount").value(1));

        mockMvc.perform(post("/api/community/resumes/{id}/favorite", id)
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorited").value(true))
                .andExpect(jsonPath("$.data.favoriteCount").value(1));

        mockMvc.perform(post("/api/community/resumes/{id}/comments", id)
                        .with(bearer(viewerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "结构很清晰，项目亮点也比较明确。"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(1))
                .andExpect(jsonPath("$.data.comments[0].username").value(viewerUsername))
                .andExpect(jsonPath("$.data.comments[0].content").value("结构很清晰，项目亮点也比较明确。"));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .with(bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(3));

        mockMvc.perform(get("/api/notifications")
                        .with(bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.type == 'LIKE')]").exists())
                .andExpect(jsonPath("$.data[?(@.type == 'FAVORITE')]").exists())
                .andExpect(jsonPath("$.data[?(@.type == 'COMMENT')]").exists())
                .andExpect(jsonPath("$.data[0].resumeId").value(id));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(0));

        mockMvc.perform(post("/api/notifications/read-all")
                        .with(bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .with(bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(0));

        mockMvc.perform(get("/api/community/resumes/{id}", id)
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likeCount").value(1))
                .andExpect(jsonPath("$.data.favoriteCount").value(1))
                .andExpect(jsonPath("$.data.commentCount").value(1));
    }

    @Test
    void publicResumeContactAccessRequiresOwnerApproval() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String ownerToken = registerToken("contact_owner_" + suffix);
        String viewerToken = registerToken("contact_viewer_" + suffix);

        String responseBody = mockMvc.perform(post("/api/resume-documents")
                        .with(bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "联系方式授权简历",
                                  "position": "Java 后端开发工程师",
                                  "templateTitle": "简洁模板",
                                  "resume": {
                                    "name": "授权测试用户",
                                    "title": "Java 后端开发工程师",
                                    "contacts": ["contact@example.com", "13800000000"],
                                    "summary": "具备 Java 后端开发经验。",
                                    "skills": ["Java", "Spring Boot"],
                                    "projects": [],
                                    "work": [],
                                    "education": {
                                      "school": "测试大学",
                                      "major": "软件工程",
                                      "period": "2022.09 - 2026.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = objectMapper.readTree(responseBody).path("data").path("id").asText();

        mockMvc.perform(post("/api/resume-documents/{id}/share", id)
                        .with(bearer(ownerToken))
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resume.contacts[0]").value(org.hamcrest.Matchers.not("contact@example.com")))
                .andExpect(jsonPath("$.data.resume.contacts[1]").value(org.hamcrest.Matchers.not("13800000000")));

        mockMvc.perform(get("/api/public/resume-documents/{id}/contact-access", id)
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authenticated").value(true))
                .andExpect(jsonPath("$.data.granted").value(false));

        MockHttpServletResponse maskedPdf = mockMvc.perform(get("/api/public/resume-documents/{id}/download", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        try (PDDocument maskedDocument = Loader.loadPDF(maskedPdf.getContentAsByteArray())) {
            assertThat(new PDFTextStripper().getText(maskedDocument)).doesNotContain("contact@example.com");
        }

        mockMvc.perform(post("/api/resume-documents/{id}/contact-access/request", id)
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requested").value(true))
                .andExpect(jsonPath("$.data.granted").value(false));

        String notificationsBody = mockMvc.perform(get("/api/notifications").with(bearer(ownerToken)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String notificationId = "";
        for (var notification : objectMapper.readTree(notificationsBody).path("data")) {
            if ("CONTACT_REQUEST".equals(notification.path("type").asText())) {
                notificationId = notification.path("id").asText();
                break;
            }
        }
        assertThat(notificationId).isNotBlank();

        mockMvc.perform(post("/api/resume-documents/{id}/contact-access/approve", id)
                        .with(bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notificationId\":\"" + notificationId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.granted").value(true));

        mockMvc.perform(get("/api/public/resume-documents/{id}/contact-access", id)
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.granted").value(true));

        MockHttpServletResponse originalPdf = mockMvc.perform(get("/api/public/resume-documents/{id}/download", id)
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        try (PDDocument originalDocument = Loader.loadPDF(originalPdf.getContentAsByteArray())) {
            assertThat(new PDFTextStripper().getText(originalDocument)).contains("contact@example.com");
        }
    }

    @Test
    void communityShowsResumesMadePublicByEditFormToOtherUsers() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String ownerUsername = "community_edit_owner_" + suffix;
        String viewerUsername = "community_edit_viewer_" + suffix;
        String ownerToken = registerToken(ownerUsername);
        String viewerToken = registerToken(viewerUsername);

        String responseBody = mockMvc.perform(post("/api/resume-documents")
                        .with(bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "编辑公开简历",
                                  "position": "Java 后端开发工程师",
                                  "templateTitle": "简洁模板",
                                  "resume": {
                                    "name": "编辑公开用户",
                                    "title": "Java 后端开发工程师",
                                    "contacts": ["edit-community@example.com"],
                                    "summary": "具备 Spring Boot 项目经验。",
                                    "skills": ["Java", "Spring Boot"],
                                    "projects": [],
                                    "work": [],
                                    "education": {
                                      "school": "测试大学",
                                      "major": "软件工程",
                                      "period": "2022.09 - 2026.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = objectMapper.readTree(responseBody).path("data").path("id").asText();

        mockMvc.perform(put("/api/resume-documents/{id}", id)
                        .with(bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "编辑公开简历",
                                  "position": "Java 后端开发工程师",
                                  "templateTitle": "简洁模板",
                                  "publicVisible": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicVisible").value(true));

        mockMvc.perform(put("/api/resume-documents/{id}", id)
                        .with(bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "编辑公开简历-改名",
                                  "position": "Java 后端开发工程师",
                                  "templateTitle": "简洁模板"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicVisible").value(true));

        mockMvc.perform(get("/api/community/resumes")
                        .with(bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')]").doesNotExist());

        mockMvc.perform(get("/api/community/resumes")
                        .with(bearer(viewerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')]").exists())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')].ownerName").value(ownerUsername));
    }

    @Test
    void uploadedResumeCanBeArchivedDownloadedAndReviewed() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "old-resume.txt",
                MediaType.TEXT_PLAIN_VALUE,
                """
                        张三
                        13800000000 zhangsan@example.com
                        Java 后端开发工程师
                        本科 软件工程
                        项目经历：负责 Spring Boot、MySQL、Redis 智能简历系统接口设计。
                        优化接口响应时间从 300ms 降低到 120ms。
                        """.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        String responseBody = perform(multipart("/api/resume-documents/upload")
                        .file(file)
                        .param("name", "历史简历")
                        .param("position", "Java 后端开发工程师"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("历史简历"))
                .andExpect(jsonPath("$.data.sourceType").value("uploaded"))
                .andExpect(jsonPath("$.data.review.source").value("评分排队中"))
                .andExpect(jsonPath("$.data.contentType").value(MediaType.TEXT_PLAIN_VALUE))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String id = objectMapper.readTree(responseBody).path("data").path("id").asText();
        Path uploadedFile = Path.of("target/test-uploads", id, "old-resume.txt");
        assertThat(Files.exists(uploadedFile)).isTrue();

        perform(post("/api/resume-documents/{id}/review", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score").value(org.hamcrest.Matchers.greaterThan(50)))
                .andExpect(jsonPath("$.data.suggestions.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        perform(get("/api/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.review.score").value(org.hamcrest.Matchers.greaterThan(50)));

        String pointsBefore = perform(get("/api/points")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int balance = objectMapper.readTree(pointsBefore).path("data").path("account").path("balance").asInt();
        perform(post("/api/resume-documents/{id}/review", id))
                .andExpect(status().isOk());
        perform(get("/api/points")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.account.balance").value(balance));

        perform(get("/api/resume-documents/{id}/text", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.containsString("13800000000")))
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.containsString("zhangsan@example.com")));

        perform(post("/api/resume-documents/{id}/share", id)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value("http://localhost:5173/share/resumes/" + id));

        String publicTextBody = mockMvc.perform(get("/api/public/resume-documents/{id}/text", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.containsString("Spring Boot")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String publicText = objectMapper.readTree(publicTextBody).path("data").asText();
        assertThat(publicText).contains("138****0000");
        assertThat(publicText).contains("zha***@example.com");
        assertThat(publicText).doesNotContain("13800000000");
        assertThat(publicText).doesNotContain("zhangsan@example.com");
        assertThat(publicText).doesNotContain("张三");

        mockMvc.perform(get("/api/public/resume-documents/{id}/download", id))
                .andExpect(status().isForbidden());

        MockHttpServletResponse download = perform(get("/api/resume-documents/{id}/download", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        assertThat(download.getContentType()).isEqualTo(MediaType.TEXT_PLAIN_VALUE);
        assertThat(download.getContentAsString()).contains("Spring Boot");

        MockHttpServletResponse inlinePreview = perform(get("/api/resume-documents/{id}/download", id)
                        .queryParam("inline", "true"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        assertThat(inlinePreview.getHeader("Content-Disposition")).contains("inline");

        perform(delete("/api/resume-documents/{id}", id))
                .andExpect(status().isOk());
        assertThat(Files.exists(uploadedFile)).isFalse();
        assertThat(Files.exists(uploadedFile.getParent())).isFalse();
    }

    @Test
    void uploadedPdfResumePublicThumbnailIsMaskedImage() throws Exception {
        MockHttpServletResponse exported = perform(post("/api/resumes/export/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "简洁模板",
                                  "resume": {
                                    "name": "张三",
                                    "title": "Java 后端开发工程师",
                                    "contacts": ["13800000000", "zhangsan@example.com"],
                                    "summary": "具备 Spring Boot 项目经验。",
                                    "skills": ["Java", "Spring Boot"],
                                    "projects": [],
                                    "work": [],
                                    "education": {
                                      "school": "测试大学",
                                      "major": "软件工程",
                                      "period": "2022.09 - 2026.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "old-resume.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                exported.getContentAsByteArray()
        );

        String responseBody = perform(multipart("/api/resume-documents/upload")
                        .file(file)
                        .param("name", "PDF历史简历")
                        .param("position", "Java 后端开发工程师"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sourceType").value("uploaded"))
                .andExpect(jsonPath("$.data.contentType").value(MediaType.APPLICATION_PDF_VALUE))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String id = objectMapper.readTree(responseBody).path("data").path("id").asText();
        assertThat(Files.exists(Path.of("target/test-uploads", id, "thumbnail.png"))).isTrue();
        assertThat(Files.exists(Path.of("target/test-uploads", id, "public-thumbnail-v2.png"))).isTrue();

        perform(post("/api/resume-documents/{id}/share", id)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk());

        MockHttpServletResponse publicPdf = mockMvc.perform(get("/api/public/resume-documents/{id}/download", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        assertThat(publicPdf.getContentType()).isEqualTo(MediaType.APPLICATION_PDF_VALUE);
        assertThat(new String(publicPdf.getContentAsByteArray(), 0, 4)).isEqualTo("%PDF");
        try (PDDocument maskedDocument = Loader.loadPDF(publicPdf.getContentAsByteArray())) {
            String maskedText = new PDFTextStripper().getText(maskedDocument);
            assertThat(maskedText).doesNotContain("13800000000");
            assertThat(maskedText).doesNotContain("zhangsan@example.com");
        }

        MockHttpServletResponse thumbnail = mockMvc.perform(get("/api/public/resume-documents/{id}/thumbnail", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        byte[] thumbnailBytes = thumbnail.getContentAsByteArray();
        assertThat(thumbnail.getContentType()).isEqualTo(MediaType.IMAGE_PNG_VALUE);
        assertThat(thumbnailBytes).hasSizeGreaterThan(8);
        assertThat(thumbnailBytes[0]).isEqualTo((byte) 0x89);
        assertThat(thumbnailBytes[1]).isEqualTo((byte) 'P');
        assertThat(thumbnailBytes[2]).isEqualTo((byte) 'N');
        assertThat(thumbnailBytes[3]).isEqualTo((byte) 'G');
    }

    @Test
    void projectCanBeCreatedOptimizedAndDeleted() throws Exception {
        perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "project-test",
                                  "name": "校园招聘平台",
                                  "role": "后端开发",
                                  "period": "2026.03 - 2026.05",
                                  "tags": ["Spring Boot", "MyBatis-Plus"],
                                  "description": "负责接口开发。",
                                  "responsibilities": ["完成岗位模块接口"],
                                  "highlights": ["接口响应稳定"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("project-test"))
                .andExpect(jsonPath("$.data.name").value("校园招聘平台"));

        perform(post("/api/projects/project-test/optimize"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("负责接口开发。"));

        perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'project-test')]").exists());

        perform(delete("/api/projects/project-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'project-test')]").doesNotExist());
    }

    @Test
    void skillCanBeAddedAndExtractedFromTargetRole() throws Exception {
        perform(post("/api/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category": "后端开发",
                                  "name": "Spring AI",
                                  "level": "熟悉",
                                  "percent": 68
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.title == '后端开发')].skills[?(@.name == 'Spring AI')]").exists());

        perform(post("/api/skills/extract")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetRole": "Java 后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void historyRecordCanBeSavedAndDeleted() throws Exception {
        perform(post("/api/history")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "history-test",
                                  "name": "Java后端工程师_测试版.pdf",
                                  "version": "V1.0 • 测试保存",
                                  "target": "Java 后端开发工程师",
                                  "score": 88,
                                  "status": "已保存",
                                  "time": "2026-05-17 18:30",
                                  "icon": "document",
                                  "tone": "blue",
                                  "resume": {
                                    "name": "张三",
                                    "title": "Java 后端开发工程师",
                                    "contacts": ["zhangsan@example.com"],
                                    "summary": "具备 Spring Boot 项目交付经验。",
                                    "skills": ["Spring Boot", "MyBatis-Plus"],
                                    "projects": [],
                                    "work": [],
                                    "education": {
                                      "school": "南京大学",
                                      "major": "软件工程",
                                      "period": "2022.09 - 2026.06"
                                    }
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("history-test"))
                .andExpect(jsonPath("$.data.resume.title").value("Java 后端开发工程师"));

        perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'history-test')].resume.title").value("Java 后端开发工程师"));

        perform(delete("/api/history/history-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'history-test')]").doesNotExist());
    }
}
