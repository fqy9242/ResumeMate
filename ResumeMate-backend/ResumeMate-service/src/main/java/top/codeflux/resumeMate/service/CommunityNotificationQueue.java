package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.persistence.NotificationRepository;

import java.util.Optional;

@Service
public class CommunityNotificationQueue {

    private static final TypeReference<CommunityNotificationEvent> EVENT_TYPE = new TypeReference<>() {
    };

    private final RedisSupportService redisSupportService;
    private final NotificationRepository notificationRepository;
    private final NotificationEmailService notificationEmailService;
    private final boolean mqEnabled;
    private final String queueKey;

    public CommunityNotificationQueue(
            RedisSupportService redisSupportService,
            NotificationRepository notificationRepository,
            NotificationEmailService notificationEmailService,
            @Value("${resumemate.redis.mq.enabled:true}") boolean mqEnabled,
            @Value("${resumemate.redis.mq.community-notification-key:mq:community-notifications}") String queueKey
    ) {
        this.redisSupportService = redisSupportService;
        this.notificationRepository = notificationRepository;
        this.notificationEmailService = notificationEmailService;
        this.mqEnabled = mqEnabled;
        this.queueKey = queueKey;
    }

    public void publish(String resumeId, String actorUserId, String type) {
        CommunityNotificationEvent event = new CommunityNotificationEvent(resumeId, actorUserId, type);
        if (!mqEnabled || !redisSupportService.leftPushJson(queueKey, event)) {
            createNow(event);
        }
    }

    public Optional<CommunityNotificationEvent> poll() {
        if (!mqEnabled) {
            return Optional.empty();
        }
        return redisSupportService.rightPopJson(queueKey, EVENT_TYPE);
    }

    public void requeue(CommunityNotificationEvent event) {
        if (mqEnabled) {
            redisSupportService.leftPushJson(queueKey, event);
        }
    }

    public void createNow(CommunityNotificationEvent event) {
        if (event == null) {
            return;
        }
        String ownerId = notificationRepository.createCommunityNotification(
                event.resumeId(),
                event.actorUserId(),
                event.type()
        );
        if (ownerId != null && !ownerId.isBlank()) {
            redisSupportService.delete("notifications:unread:" + ownerId);
            redisSupportService.delete("notifications:list:" + ownerId);
            notificationEmailService.sendNotificationEmail(event.resumeId(), event.actorUserId(), event.type());
        }
    }
}
