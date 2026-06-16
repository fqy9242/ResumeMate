package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

@Service
public class RedisSupportService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String keyPrefix;

    public RedisSupportService(
            StringRedisTemplate redisTemplate,
            @Value("${resumemate.redis.enabled:true}") boolean enabled,
            @Value("${resumemate.redis.key-prefix:resumemate}") String keyPrefix
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper().findAndRegisterModules();
        this.enabled = enabled;
        this.keyPrefix = normalizePrefix(keyPrefix);
    }

    public <T> Optional<T> getJson(String key, TypeReference<T> type) {
        if (!enabled) {
            return Optional.empty();
        }
        try {
            String value = redisTemplate.opsForValue().get(namespaced(key));
            if (value == null || value.isBlank()) {
                return Optional.empty();
            }
            return Optional.ofNullable(objectMapper.readValue(value, type));
        } catch (RuntimeException | java.io.IOException error) {
            return Optional.empty();
        }
    }

    public void setJson(String key, Object value, Duration ttl) {
        if (!enabled || value == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(value);
            if (ttl == null || ttl.isZero() || ttl.isNegative()) {
                redisTemplate.opsForValue().set(namespaced(key), json);
            } else {
                redisTemplate.opsForValue().set(namespaced(key), json, ttl);
            }
        } catch (RuntimeException | java.io.IOException ignored) {
            // Redis is an optimization layer; database flow remains authoritative.
        }
    }

    public void delete(String key) {
        if (!enabled) {
            return;
        }
        try {
            redisTemplate.delete(namespaced(key));
        } catch (RuntimeException ignored) {
            // ignore cache failures
        }
    }

    public void deleteByPrefix(String prefix) {
        if (!enabled) {
            return;
        }
        try {
            Set<String> keys = redisTemplate.keys(namespaced(prefix) + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (RuntimeException ignored) {
            // ignore cache failures
        }
    }

    public boolean leftPushJson(String key, Object value) {
        if (!enabled || value == null) {
            return false;
        }
        try {
            redisTemplate.opsForList().leftPush(namespaced(key), objectMapper.writeValueAsString(value));
            return true;
        } catch (RuntimeException | java.io.IOException error) {
            return false;
        }
    }

    public <T> Optional<T> rightPopJson(String key, TypeReference<T> type) {
        if (!enabled) {
            return Optional.empty();
        }
        try {
            String value = redisTemplate.opsForList().rightPop(namespaced(key));
            if (value == null || value.isBlank()) {
                return Optional.empty();
            }
            return Optional.ofNullable(objectMapper.readValue(value, type));
        } catch (RuntimeException | java.io.IOException error) {
            return Optional.empty();
        }
    }

    private String namespaced(String key) {
        String value = key == null ? "" : key.trim();
        return keyPrefix + ":" + value;
    }

    private String normalizePrefix(String value) {
        String text = value == null ? "" : value.trim();
        return text.isBlank() ? "resumemate" : text.replaceAll(":+$", "");
    }
}
