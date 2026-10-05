package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import top.codeflux.resumeMate.domain.AiModels.OptimizationRequest;
import top.codeflux.resumeMate.domain.AiModels.HelpAssistantAnswer;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "BIGO_AI_KEY=local-test-key",
        "spring.ai.openai.api-key=${BIGO_AI_KEY:}",
        "spring.ai.openai.chat.options.model=test-model",
        "spring.ai.openai.chat.timeout=5s",
        "spring.ai.openai.chat.max-retries=0",
        "resumemate.redis.enabled=false",
        "resumemate.redis.mq.enabled=false",
        "resumemate.rag.auto-seed=false"
})
@DirtiesContext
@Timeout(15)
class SpringAiTransportIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Queue<String> REPLIES = new ConcurrentLinkedQueue<>();
    private static final Queue<JsonNode> REQUESTS = new ConcurrentLinkedQueue<>();
    private static final HttpServer SERVER = startServer();

    @Autowired
    private ResumeAiService service;
    @MockitoBean
    private ResumeDataService data;
    @MockitoBean
    private PointService points;

    @DynamicPropertySource
    static void localEndpoint(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.openai.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
    }

    @BeforeEach
    void resetReplies() {
        REPLIES.clear();
        REQUESTS.clear();
    }

    @AfterAll
    static void stopServer() {
        SERVER.stop(0);
    }

    @Test
    void realSpringAiClientSendsMessagesAndStructuredOutputOptions() throws Exception {
        enqueueContent("{\"score\":82}");
        assertThat(call().path("score").asInt()).isEqualTo(82);
        JsonNode request = REQUESTS.element();
        assertThat(request.path("model").asText()).isEqualTo("test-model");
        assertThat(request.path("response_format").path("type").asText()).isEqualTo("json_object");
        assertThat(request.path("messages").get(0).path("role").asText()).isEqualTo("system");
        assertThat(request.path("messages").get(1).path("content").asText()).isEqualTo("test user");
    }

    @Test
    void rawNewlineInsideModelJsonIsEscapedWithoutAnotherRequest() throws Exception {
        enqueueContent("{\"summary\":\"line one\nline two\"}");
        assertThat(call().path("summary").asText()).isEqualTo("line one\nline two");
        assertThat(REQUESTS).hasSize(1);
    }

    @Test
    void truncatedModelJsonUsesOneMaintainedRepairPrompt() throws Exception {
        enqueueContent("{\"summary\":\"unfinished");
        enqueueContent("{\"summary\":\"repaired\"}");
        assertThat(call().path("summary").asText()).isEqualTo("repaired");
        assertThat(REQUESTS).hasSize(2);
        assertThat(REQUESTS.stream().skip(1).findFirst().orElseThrow().toString()).contains("unfinished");
    }

    @Test
    void emptyContentFailsInsteadOfRemainingPending() throws Exception {
        enqueueContent("");
        assertThatThrownBy(this::call).hasRootCauseMessage("Spring AI response content is empty");
        assertThat(REQUESTS).hasSize(1);
    }

    @Test
    void brokenHttpJsonFailsWithinTheBoundedRequest() {
        REPLIES.add("{\"choices\":[");
        assertThatThrownBy(this::call).isInstanceOf(RuntimeException.class);
        assertThat(REQUESTS).hasSize(1);
    }

    @Test
    void selectedArchiveAndJdAreIncludedInsteadOfAnotherWorkingResume() throws Exception {
        ResumeArchive selected = JSON.readValue("""
                {"id":"selected-archive","position":"Backend developer",
                 "resume":{"name":"Selected","summary":"SELECTED-RESUME-ONLY","skills":["Java"]}}
                """, ResumeArchive.class);
        when(data.getResumeArchive("selected-archive")).thenReturn(selected);
        when(data.getPreviewResume()).thenReturn(JSON.readValue("""
                {"name":"Other","summary":"OTHER-RESUME-ONLY","skills":["Python"]}
                """, ResumeDocumentData.class));
        enqueueContent("""
                {"suggestions":[{"tag":"Summary","original":"SELECTED-RESUME-ONLY","optimized":"Improved selected resume"}]}
                """);
        ObjectMapper requestJson = JSON.copy().disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        service.optimizeResume(requestJson.readValue("""
                {"targetRole":"Backend developer","resumeDocumentId":"selected-archive","jdText":"JD-TRANSACTION-EVIDENCE"}
                """, OptimizationRequest.class));

        String request = REQUESTS.element().toString();
        assertThat(request).contains("SELECTED-RESUME-ONLY", "JD-TRANSACTION-EVIDENCE");
        assertThat(request).doesNotContain("OTHER-RESUME-ONLY");
    }

    @Test
    void nullModelJsonIsRepairedInsteadOfAcceptedAsAiResult() throws Exception {
        enqueueContent("null");
        enqueueContent("{\"score\":82}");
        assertThat(call().path("score").asInt()).isEqualTo(82);
        assertThat(REQUESTS).hasSize(2);
    }

    @Test
    void optimizationKeepsTheCompleteOriginalForExactReplacement() throws Exception {
        String original = "Original project evidence with a long explanation. ".repeat(6);
        String optimized = "Improved project explanation that retains all supplied evidence. ".repeat(6);
        ResumeDocumentData draft = JSON.readValue(JSON.writeValueAsString(Map.of(
                "name", "Selected", "summary", original, "skills", List.of("Java")
        )), ResumeDocumentData.class);
        enqueueContent(JSON.writeValueAsString(Map.of("suggestions", List.of(Map.of(
                "tag", "Summary", "original", original, "optimized", optimized
        )))));

        var suggestions = service.optimizeResume(new OptimizationRequest("Backend developer", "", draft, ""));

        assertThat(suggestions).hasSize(1);
        assertThat(suggestions.get(0).original()).isEqualTo(original.trim());
        assertThat(suggestions.get(0).optimized()).isEqualTo(optimized.trim());
    }

    @Test
    void emptyModelObjectIsRepairedInsteadOfAcceptedAsAiResult() throws Exception {
        enqueueContent("{}");
        enqueueContent("{\"score\":82}");
        assertThat(call().path("score").asInt()).isEqualTo(82);
        assertThat(REQUESTS).hasSize(2);
    }

    @Test
    void offlineHelpDoesNotPromiseUnmaskedGeneratedResumeSharing() {
        HelpAssistantAnswer answer = ReflectionTestUtils.invokeMethod(service, "localHelpAnswer",
                "How to 分享生成的简历?", "", List.of(), "offline");
        assertThat(answer.answer()).contains("脱敏", "批准");
        assertThat(answer.answer()).doesNotContain("保留完整内容");
    }

    @Test
    void localOptimizationDirectionsAreNotAutomaticallyApplicable() throws Exception {
        ResumeDocumentData draft = JSON.readValue("""
                {"name":"Student","summary":"Short profile","skills":["Java"],"projects":[],"work":[]}
                """, ResumeDocumentData.class);
        List<?> suggestions = ReflectionTestUtils.invokeMethod(service, "localOptimizeSuggestions", draft,
                "Backend developer", "AI unavailable");

        assertThat(suggestions).isNotEmpty();
        suggestions.forEach(item -> {
            JsonNode value = JSON.valueToTree(item);
            assertThat(value.has("autoApplicable")).isTrue();
            assertThat(value.path("autoApplicable").asBoolean()).isFalse();
            assertThat(value.path("desc").asText()).contains("AI unavailable");
        });
    }

    private JsonNode call() {
        return ReflectionTestUtils.invokeMethod(service, "callJsonCompletion", "test system", "test user", 5);
    }

    private void enqueueContent(String content) throws Exception {
        REPLIES.add(JSON.writeValueAsString(Map.of(
                "id", "test-response", "object", "chat.completion", "created", 1, "model", "test-model",
                "choices", List.of(Map.of("index", 0, "finish_reason", "stop",
                        "message", Map.of("role", "assistant", "content", content))),
                "usage", Map.of("prompt_tokens", 10, "completion_tokens", 10, "total_tokens", 20)
        )));
    }

    private static HttpServer startServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                REQUESTS.add(JSON.readTree(exchange.getRequestBody()));
                String reply = REPLIES.poll();
                byte[] bytes = (reply == null ? "{}" : reply).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(reply == null ? 500 : 200, bytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(bytes);
                } finally {
                    exchange.close();
                }
            });
            server.start();
            return server;
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }
}
