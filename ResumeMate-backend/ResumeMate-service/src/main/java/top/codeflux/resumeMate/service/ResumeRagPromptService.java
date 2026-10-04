package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ResumeRagPromptService {

    private static final Logger log = LoggerFactory.getLogger(ResumeRagPromptService.class);
    private static final int DEFAULT_CONTEXT_LIMIT = 4;
    private static final int DEFAULT_MAX_CONTEXT_LENGTH = 5000;

    private final ResumeRagService resumeRagService;
    private final PromptTemplateService promptTemplateService;

    public ResumeRagPromptService(
            ResumeRagService resumeRagService,
            PromptTemplateService promptTemplateService
    ) {
        this.resumeRagService = resumeRagService;
        this.promptTemplateService = promptTemplateService;
    }

    public RenderedRagPrompt render(
            String templateName,
            Map<String, String> variables,
            String retrievalQuery
    ) {
        return render(templateName, variables, retrievalQuery, DEFAULT_CONTEXT_LIMIT, DEFAULT_MAX_CONTEXT_LENGTH);
    }

    public RenderedRagPrompt render(
            String templateName,
            Map<String, String> variables,
            String retrievalQuery,
            int contextLimit,
            int maxContextLength
    ) {
        String context = resumeRagService.retrieveContext(compact(retrievalQuery, 12000), contextLimit);
        String promptContext = compact(context, Math.max(500, maxContextLength));
        Map<String, String> values = new LinkedHashMap<>(variables == null ? Map.of() : variables);
        values.put("ragContext", promptContext);
        String content = promptTemplateService.render(templateName, values);
        log.info("RAG prompt rendered: template={}, augmented={}, contextChars={}",
                templateName, !promptContext.isBlank(), promptContext.length());
        return new RenderedRagPrompt(content, promptContext, !promptContext.isBlank());
    }

    private String compact(String value, int maxLength) {
        String text = value == null ? "" : value.trim();
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    public record RenderedRagPrompt(String content, String context, boolean augmented) {
    }
}
