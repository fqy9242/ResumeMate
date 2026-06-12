package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.ResumeModels.NotificationItem;
import top.codeflux.resumeMate.service.NotificationService;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<List<NotificationItem>> getNotifications() {
        return ApiResponse.ok(notificationService.getNotifications());
    }

    @GetMapping("/unread-count")
    public ApiResponse<Integer> getUnreadCount() {
        return ApiResponse.ok(notificationService.getUnreadCount());
    }

    @PostMapping("/read-all")
    public ApiResponse<Boolean> markAllRead() {
        notificationService.markAllRead();
        return ApiResponse.ok(true);
    }
}
