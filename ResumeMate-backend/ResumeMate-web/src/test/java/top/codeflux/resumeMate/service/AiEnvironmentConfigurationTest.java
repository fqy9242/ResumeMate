package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class AiEnvironmentConfigurationTest {
    private final Properties properties = loadConfiguration();

    @Test
    void chatKeyUsesBigoEnvironmentVariable() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("BIGO_AI_KEY", "bigo-test-key")
                .withProperty("OPENAI_API_KEY", "obsolete-test-key");

        assertThat(resolve(environment, "spring.ai.openai.api-key")).isEqualTo("bigo-test-key");
    }

    @Test
    void obsoleteEnvironmentVariableDoesNotEnableAi() {
        MockEnvironment environment = new MockEnvironment().withProperty("OPENAI_API_KEY", "obsolete-test-key");

        assertThat(resolve(environment, "spring.ai.openai.api-key")).isEmpty();
    }

    @Test
    void embeddingKeyFallsBackToBigoButCanBeOverridden() {
        MockEnvironment environment = new MockEnvironment().withProperty("BIGO_AI_KEY", "bigo-test-key");

        assertThat(resolve(environment, "spring.ai.openai.embedding.api-key")).isEqualTo("bigo-test-key");
        environment.setProperty("OPENAI_EMBEDDING_API_KEY", "embedding-test-key");
        assertThat(resolve(environment, "spring.ai.openai.embedding.api-key")).isEqualTo("embedding-test-key");
    }

    private String resolve(MockEnvironment environment, String key) {
        return environment.resolveRequiredPlaceholders(properties.getProperty(key));
    }

    private static Properties loadConfiguration() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        return yaml.getObject();
    }
}
