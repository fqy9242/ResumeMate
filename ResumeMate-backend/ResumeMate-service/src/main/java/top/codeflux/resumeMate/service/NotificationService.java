package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.NotificationItem;
import top.codeflux.resumeMate.persistence.NotificationRepository;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public List<NotificationItem> getNotifications() {
        return notificationRepository.findMine();
    }

    public int getUnreadCount() {
        return notificationRepository.unreadCount();
    }

    public void markAllRead() {
        notificationRepository.markAllRead();
    }
}
