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
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.ai.openai.api-key=local-test-key",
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
