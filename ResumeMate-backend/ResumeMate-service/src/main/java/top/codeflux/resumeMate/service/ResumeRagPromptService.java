package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ResumeRagPromptService {

    private static final Logger log = LoggerFactory.getLogger(ResumeRagPromptService.class);
    private static final int DEFAULT_CONTEXT_LIMIT = 4;
    private static final int DEFAULT_MAX_RETRIEVAL_QUERY_LENGTH = 5000;

    private final ResumeRagService resumeRagService;
    private final PromptTemplateService promptTemplateService;
    private final PromptTemplate advisorPromptTemplate;

    public ResumeRagPromptService(
            ResumeRagService resumeRagService,
            PromptTemplateService promptTemplateService
    ) {
        this.resumeRagService = resumeRagService;
        this.promptTemplateService = promptTemplateService;
        this.advisorPromptTemplate = new PromptTemplate(promptTemplateService.load("rag-advisor-user.txt"));
    }

    public RenderedRagPrompt render(
            String templateName,
            Map<String, String> variables,
            String retrievalQuery
    ) {
        return render(templateName, variables, retrievalQuery, DEFAULT_CONTEXT_LIMIT, DEFAULT_MAX_RETRIEVAL_QUERY_LENGTH);
    }

    public RenderedRagPrompt render(
            String templateName,
            Map<String, String> variables,
            String retrievalQuery,
            int contextLimit,
            int maxRetrievalQueryLength
    ) {
        String content = promptTemplateService.render(templateName, variables == null ? Map.of() : variables);
        String retrievalHint = compact(retrievalQuery, Math.max(500, maxRetrievalQueryLength));
        if (!retrievalHint.isBlank()) {
            content = "知识检索主题：" + retrievalHint + "\n\n" + content;
        }
        Advisor advisor = null;
        if (resumeRagService.isEnabled()) {
            advisor = QuestionAnswerAdvisor.builder(resumeRagService.vectorStore())
                    .searchRequest(resumeRagService.advisorSearchRequest(contextLimit))
                    .promptTemplate(advisorPromptTemplate)
                    .build();
        }
        log.info("Spring AI RAG advisor prepared: template={}, advisor={}, requestedTopK={}",
                templateName, advisor == null ? "disabled" : "QuestionAnswerAdvisor", contextLimit);
        return new RenderedRagPrompt(content, advisor, advisor != null);
    }

    private String compact(String value, int maxLength) {
        String text = value == null ? "" : value.trim();
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    public record RenderedRagPrompt(String content, Advisor advisor, boolean augmented) {
    }
}
