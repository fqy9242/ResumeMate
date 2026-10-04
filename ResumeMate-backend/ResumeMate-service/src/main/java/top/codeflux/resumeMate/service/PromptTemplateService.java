package top.codeflux.resumeMate.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PromptTemplateService {

    private static final String PROMPT_ROOT = "prompts/";
    private static final Pattern UNRESOLVED_VARIABLE = Pattern.compile("\\{\\{([A-Za-z0-9_.-]+)}}");

    public String load(String filename) {
        String resourcePath = PROMPT_ROOT + filename;
        try (InputStream inputStream = new ClassPathResource(resourcePath).getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("Failed to load prompt template: " + resourcePath, error);
        }
    }

    public String render(String filename, Map<String, String> variables) {
        String template = load(filename);
        Matcher placeholders = UNRESOLVED_VARIABLE.matcher(template);
        StringBuffer rendered = new StringBuffer(template.length());
        while (placeholders.find()) {
            String variable = placeholders.group(1);
            if (!variables.containsKey(variable)) {
                throw new IllegalArgumentException(
                        "Missing prompt variable '" + variable + "' for template " + filename
                );
            }
            placeholders.appendReplacement(rendered, Matcher.quoteReplacement(safe(variables.get(variable))));
        }
        placeholders.appendTail(rendered);
        return rendered.toString();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
