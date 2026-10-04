package top.codeflux.resumeMate.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "resumemate.background.enabled", havingValue = "true", matchIfMissing = true)
public class CommunityNotificationConsumer {

    private final CommunityNotificationQueue queue;

    public CommunityNotificationConsumer(CommunityNotificationQueue queue) {
        this.queue = queue;
    }

    @Scheduled(fixedDelayString = "${resumemate.redis.mq.poll-delay-ms:2000}")
    public void drain() {
        for (int i = 0; i < 20; i++) {
            var event = queue.poll();
            if (event.isEmpty()) {
                return;
            }
            try {
                queue.createNow(event.get());
            } catch (RuntimeException error) {
                queue.requeue(event.get());
                return;
            }
        }
    }
}
