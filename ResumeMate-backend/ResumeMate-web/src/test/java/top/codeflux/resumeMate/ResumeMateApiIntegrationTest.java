package top.codeflux.resumeMate;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ResumeMateApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void dashboardReturnsStatsAndQuickActions() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.stats[0].label").value("简历生成次数"))
                .andExpect(jsonPath("$.data.quickActions[?(@.route == 'generate')]").exists());
    }

    @Test
    void referenceDataEndpointsReturnContentForFrontendPages() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("企业级智能客服中台"));

        mockMvc.perform(get("/api/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].skills[0].name").value("Vue.js"));

        mockMvc.perform(get("/api/resumes/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].active").value(true));

        mockMvc.perform(get("/api/resumes/preview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("林晓明"));

        mockMvc.perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].score").value(92));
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
                .andExpect(jsonPath("$.data.keywords[0]").value("前端架构"));

        mockMvc.perform(get("/api/match/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalScore").value(82));

        mockMvc.perform(get("/api/optimize/suggestions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].optimized").value("主导核心业务的前端架构与开发，通过懒加载与资源分包策略，提升页面加载性能 30%，显著优化用户体验。"));

        mockMvc.perform(post("/api/resumes/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateTitle": "技术岗模板",
                                  "targetRole": "高级前端开发工程师"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("高级前端开发工程师"));
    }

    @Test
    void profileCanBeLoadedAndSaved() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").isNotEmpty());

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
                                  "name": "李明博",
                                  "title": "高级前端开发工程师",
                                  "contacts": ["limingbo@example.com", "13800000000"],
                                  "summary": "专注于高性能 Web 应用构建与前端架构设计。",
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
                                    "school": "上海交通大学",
                                    "major": "计算机科学与技术",
                                    "period": "2014.09 - 2018.06"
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
            assertThat(text).contains("李明博");
            assertThat(text).contains("后端 PDF 导出");
        }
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
                .andExpect(jsonPath("$.data.description").value("主导校园招聘平台后端接口设计与实现，围绕岗位发布、简历投递和匹配分析构建稳定服务能力。"));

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
                .andExpect(jsonPath("$.data[0].name").value("Spring Boot"))
                .andExpect(jsonPath("$.data[1].name").value("MyBatis-Plus"));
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
