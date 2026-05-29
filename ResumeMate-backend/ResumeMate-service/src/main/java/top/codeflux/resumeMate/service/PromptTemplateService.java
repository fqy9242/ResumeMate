package top.codeflux.resumeMate.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Service
public class PromptTemplateService {

    private static final String PROMPT_ROOT = "prompts/";

    public String load(String filename) {
        String resourcePath = PROMPT_ROOT + filename;
        try (InputStream inputStream = new ClassPathResource(resourcePath).getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("Failed to load prompt template: " + resourcePath, error);
        }
    }

    public String render(String filename, Map<String, String> variables) {
        String rendered = load(filename);
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", safe(entry.getValue()));
        }
        return rendered;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
