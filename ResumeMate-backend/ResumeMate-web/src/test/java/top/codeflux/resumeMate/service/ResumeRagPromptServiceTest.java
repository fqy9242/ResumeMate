package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResumeRagPromptServiceTest {

    @Test
    void preparesOfficialSpringAiQuestionAnswerAdvisor() {
        ResumeRagService ragService = mock(ResumeRagService.class);
        VectorStore vectorStore = mock(VectorStore.class);
        when(ragService.isEnabled()).thenReturn(true);
        when(ragService.vectorStore()).thenReturn(vectorStore);
        when(ragService.advisorSearchRequest(4)).thenReturn(SearchRequest.builder().topK(4).build());
        ResumeRagPromptService service = new ResumeRagPromptService(ragService, new PromptTemplateService());

        ResumeRagPromptService.RenderedRagPrompt prompt = service.render(
                "resume-optimization-user.txt",
                Map.of(
                        "targetRole", "Java后端开发工程师",
                        "resumeText", "负责订单接口开发",
                        "jdText", "使用 Spring Boot 开发订单服务",
                        "resumeStructure", "{\"summary\":\"负责订单接口开发\"}"
                ),
                "Java后端简历优化"
        );

        assertThat(prompt.augmented()).isTrue();
        assertThat(prompt.advisor()).isInstanceOf(QuestionAnswerAdvisor.class);
        assertThat(prompt.content())
                .contains("知识检索主题：Java后端简历优化")
                .contains("负责订单接口开发")
                .contains("使用 Spring Boot 开发订单服务")
                .doesNotContain("{{ragContext}}");
    }

    @Test
    void advisorInjectsRetrievedKnowledgeIntoTheFinalChatClientRequest() {
        ResumeRagEmbeddingModel embeddingModel = new ResumeRagEmbeddingModel(
                null, false, true, 384, 1536
        );
        VectorStore vectorStore = SimpleVectorStore.builder(embeddingModel).build();
        vectorStore.add(List.of(new Document(
                "system-java-guide",
                "Java后端岗位通常要求掌握Spring Boot、MySQL、Redis和消息队列。",
                Map.of("scope", "system", "userId", "system")
        )));

        ResumeRagService ragService = mock(ResumeRagService.class);
        when(ragService.isEnabled()).thenReturn(true);
        when(ragService.vectorStore()).thenReturn(vectorStore);
        when(ragService.advisorSearchRequest(4)).thenReturn(SearchRequest.builder()
                .topK(4)
                .similarityThreshold(0.0)
                .filterExpression("scope == 'system'")
                .build());
        ResumeRagPromptService service = new ResumeRagPromptService(ragService, new PromptTemplateService());
        ResumeRagPromptService.RenderedRagPrompt rendered = service.render(
                "help-assistant-user.txt",
                Map.of("question", "Java后端岗位需要哪些技术？"),
                "Java后端岗位技术要求"
        );

        AtomicReference<Prompt> capturedPrompt = new AtomicReference<>();
        ChatModel chatModel = prompt -> {
            capturedPrompt.set(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage("已回答"))));
        };

        String response = ChatClient.create(chatModel)
                .prompt()
                .user(rendered.content())
                .advisors(rendered.advisor())
                .call()
                .content();

        assertThat(response).isEqualTo("已回答");
        assertThat(capturedPrompt.get()).isNotNull();
        assertThat(capturedPrompt.get().getContents())
                .contains("Java后端岗位通常要求掌握Spring Boot、MySQL、Redis和消息队列")
                .contains("必须以用户提供的事实为准");
    }

    @Test
    void advisorStillCallsChatModelWhenVectorRetrievalIsUnavailable() {
        VectorStore failingStore = mock(VectorStore.class);
        when(failingStore.similaritySearch(any(SearchRequest.class)))
                .thenThrow(new IllegalStateException("embedding service unavailable"));

        ResumeRagService ragService = mock(ResumeRagService.class);
        when(ragService.isEnabled()).thenReturn(true);
        when(ragService.vectorStore()).thenReturn(new ResilientVectorStore(failingStore));
        when(ragService.advisorSearchRequest(4)).thenReturn(SearchRequest.builder()
                .topK(4)
                .similarityThreshold(0.0)
                .build());
        ResumeRagPromptService service = new ResumeRagPromptService(ragService, new PromptTemplateService());
        ResumeRagPromptService.RenderedRagPrompt rendered = service.render(
                "help-assistant-user.txt",
                Map.of("question", "如何优化简历？"),
                "简历优化方法"
        );

        AtomicReference<Prompt> capturedPrompt = new AtomicReference<>();
        ChatModel chatModel = prompt -> {
            capturedPrompt.set(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage("基础回答仍然可用"))));
        };

        String response = ChatClient.create(chatModel)
                .prompt()
                .user(rendered.content())
                .advisors(rendered.advisor())
                .call()
                .content();

        assertThat(response).isEqualTo("基础回答仍然可用");
        assertThat(capturedPrompt.get()).isNotNull();
    }
}
