package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeRagPromptServiceTest {

    @Test
    void injectsRetrievedKnowledgeIntoTheFinalModelPrompt() {
        ResumeRagService ragService = mock(ResumeRagService.class);
        when(ragService.retrieveContext("Java后端简历优化", 4))
                .thenReturn("【参考1｜系统样例｜后端项目表达】\n使用职责、技术方案和真实结果组织项目描述。");
        ResumeRagPromptService service = new ResumeRagPromptService(ragService, new PromptTemplateService());

        ResumeRagPromptService.RenderedRagPrompt prompt = service.render(
                "resume-optimization-user.txt",
                Map.of(
                        "targetRole", "Java后端开发工程师",
                        "resumeText", "负责订单接口开发"
                ),
                "Java后端简历优化"
        );

        assertThat(prompt.augmented()).isTrue();
        assertThat(prompt.content())
                .contains("后端项目表达")
                .contains("职责、技术方案和真实结果")
                .doesNotContain("{{ragContext}}");
        verify(ragService).retrieveContext("Java后端简历优化", 4);
    }
}
