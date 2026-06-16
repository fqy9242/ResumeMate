package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.NotificationItem;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.NotificationRepository;

import java.time.Duration;
import java.util.List;

@Service
public class NotificationService {

    private static final TypeReference<List<NotificationItem>> NOTIFICATION_LIST_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<Integer> INTEGER_TYPE = new TypeReference<>() {
    };

    private final NotificationRepository notificationRepository;
    private final RedisSupportService redisSupportService;
    private final Duration cacheTtl;

    public NotificationService(
            NotificationRepository notificationRepository,
            RedisSupportService redisSupportService,
            @Value("${resumemate.redis.cache-ttl-seconds:60}") long cacheTtlSeconds
    ) {
        this.notificationRepository = notificationRepository;
        this.redisSupportService = redisSupportService;
        this.cacheTtl = Duration.ofSeconds(Math.max(1, cacheTtlSeconds));
    }

    public List<NotificationItem> getNotifications() {
        String userId = CurrentUserContext.requiredUserId();
        String key = "notifications:list:" + userId;
        return redisSupportService.getJson(key, NOTIFICATION_LIST_TYPE)
                .orElseGet(() -> {
                    List<NotificationItem> notifications = notificationRepository.findMine();
                    redisSupportService.setJson(key, notifications, cacheTtl);
                    return notifications;
                });
    }

    public int getUnreadCount() {
        String userId = CurrentUserContext.requiredUserId();
        String key = "notifications:unread:" + userId;
        return redisSupportService.getJson(key, INTEGER_TYPE)
                .orElseGet(() -> {
                    int count = notificationRepository.unreadCount();
                    redisSupportService.setJson(key, count, cacheTtl);
                    return count;
                });
    }

    public void markAllRead() {
        notificationRepository.markAllRead();
        String userId = CurrentUserContext.requiredUserId();
        redisSupportService.delete("notifications:unread:" + userId);
        redisSupportService.delete("notifications:list:" + userId);
    }
}
