package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ResumeGenerationQueue {

    private static final TypeReference<ResumeGenerationEvent> EVENT_TYPE = new TypeReference<>() {
    };

    private final RedisSupportService redisSupportService;
    private final boolean mqEnabled;
    private final String queueKey;

    public ResumeGenerationQueue(
            RedisSupportService redisSupportService,
            @Value("${resumemate.redis.mq.enabled:true}") boolean mqEnabled,
            @Value("${resumemate.redis.mq.resume-generation-key:mq:resume-generations}") String queueKey
    ) {
        this.redisSupportService = redisSupportService;
        this.mqEnabled = mqEnabled;
        this.queueKey = queueKey;
    }

    public boolean publish(ResumeGenerationEvent event) {
        return mqEnabled && redisSupportService.leftPushJson(queueKey, event);
    }

    public Optional<ResumeGenerationEvent> poll() {
        if (!mqEnabled) {
            return Optional.empty();
        }
        return redisSupportService.rightPopJson(queueKey, EVENT_TYPE);
    }

    public boolean requeue(ResumeGenerationEvent event) {
        return mqEnabled && redisSupportService.leftPushJson(queueKey, event);
    }
}
