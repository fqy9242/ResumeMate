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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "resumemate.auth.enabled=false",
        "resumemate.upload.type=local",
        "resumemate.upload.local.root-path=target/test-uploads",
        "spring.ai.openai.api-key="
})
@AutoConfigureMockMvc
@Transactional
class ResumeMateApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void dashboardReturnsStatsAndQuickActions() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.stats[0].label").value("简历生成次数"))
                .andExpect(jsonPath("$.data.quickActions[?(@.route == 'personal')]").exists());
    }

    @Test
    void referenceDataEndpointsReturnContentForFrontendPages() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        mockMvc.perform(get("/api/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        mockMvc.perform(get("/api/resumes/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].active").value(true));

        mockMvc.perform(get("/api/resumes/preview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        mockMvc.perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    void aiWorkflowEndpointsReturnStructuredResults() throws Exception {
        mockMvc.perform(post("/api/jd/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rawDescription": "负责前端架构设计、React/Vue 开发、性能优化和团队协作"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.keywords[?(@ == 'React')]").exists());

        mockMvc.perform(get("/api/match/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalScore").value(0));

        mockMvc.perform(get("/api/optimize/suggestions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(post("/api/resumes/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "targetRole": "后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("后端开发工程师"));
    }

    @Test
    void profileCanBeLoadedAndSaved() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").exists());

        mockMvc.perform(put("/api/profile")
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
    void generatedResumeUsesSavedProfileProjectAndSkills() throws Exception {
        mockMvc.perform(put("/api/profile")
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

        mockMvc.perform(post("/api/projects")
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

        mockMvc.perform(post("/api/skills")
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

        mockMvc.perform(post("/api/resumes/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "targetRole": "Java 后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("王小明"))
                .andExpect(jsonPath("$.data.title").value("Java 后端开发工程师"))
                .andExpect(jsonPath("$.data.contacts[0]").value("13900000002"))
                .andExpect(jsonPath("$.data.skills[?(@ == 'Spring AI（熟练）')]").exists())
                .andExpect(jsonPath("$.data.projects[?(@.name == '智能就业平台')]").exists());

        mockMvc.perform(delete("/api/projects/project-generate"))
                .andExpect(status().isOk());
    }

    @Test
    void resumeCanBeExportedAsCopyablePdfWithoutBrowserPrint() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post("/api/resumes/export/pdf")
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
        String responseBody = mockMvc.perform(post("/api/resume-documents")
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

        mockMvc.perform(get("/api/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("测试简历归档"));

        mockMvc.perform(post("/api/resume-documents/{id}/share", id)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value("http://localhost:5173/share/resumes/" + id))
                .andExpect(jsonPath("$.data.qrCodeImage").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));

        mockMvc.perform(get("/api/public/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicVisible").value(true));

        mockMvc.perform(put("/api/resume-documents/{id}", id)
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

        MockHttpServletResponse download = mockMvc.perform(get("/api/resume-documents/{id}/download", id))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        assertThat(new String(download.getContentAsByteArray(), 0, 4)).isEqualTo("%PDF");

        mockMvc.perform(delete("/api/resume-documents/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/resume-documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == '" + id + "')]").doesNotExist());
    }

    @Test
    void projectCanBeCreatedOptimizedAndDeleted() throws Exception {
        mockMvc.perform(post("/api/projects")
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

        mockMvc.perform(post("/api/projects/project-test/optimize"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("负责接口开发。"));

        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'project-test')]").exists());

        mockMvc.perform(delete("/api/projects/project-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'project-test')]").doesNotExist());
    }

    @Test
    void skillCanBeAddedAndExtractedFromTargetRole() throws Exception {
        mockMvc.perform(post("/api/skills")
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

        mockMvc.perform(post("/api/skills/extract")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetRole": "Java 后端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void historyRecordCanBeSavedAndDeleted() throws Exception {
        mockMvc.perform(post("/api/history")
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

        mockMvc.perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'history-test')].resume.title").value("Java 后端开发工程师"));

        mockMvc.perform(delete("/api/history/history-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == 'history-test')]").doesNotExist());
    }
}
