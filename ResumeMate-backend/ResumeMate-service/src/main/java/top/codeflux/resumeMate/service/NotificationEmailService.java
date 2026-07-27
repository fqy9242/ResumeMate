package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.persistence.NotificationRepository;
import top.codeflux.resumeMate.persistence.NotificationRepository.NotificationEmailTarget;

@Service
public class NotificationEmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationEmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationRepository notificationRepository;
    private final boolean enabled;
    private final String from;
    private final String subjectPrefix;
    private final String publicBaseUrl;

    public NotificationEmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationRepository notificationRepository,
            @Value("${resumemate.notification.email.enabled:false}") boolean enabled,
            @Value("${resumemate.notification.email.from:}") String from,
            @Value("${resumemate.notification.email.subject-prefix:ResumeMate}") String subjectPrefix,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${resumemate.share.public-base-url:}") String publicBaseUrl
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.notificationRepository = notificationRepository;
        this.enabled = enabled;
        this.from = clean(from).isBlank() ? clean(mailUsername) : clean(from);
        this.subjectPrefix = clean(subjectPrefix);
        this.publicBaseUrl = normalizeBaseUrl(publicBaseUrl);
    }

    @Async
    public void sendNotificationEmail(String resumeId, String actorUserId, String type) {
        if (!enabled) {
            return;
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            LOGGER.warn("Email notification is enabled, but no mail sender is available");
            return;
        }
        NotificationEmailTarget target = notificationRepository.findEmailTarget(resumeId, actorUserId).orElse(null);
        if (target == null || clean(target.ownerEmail()).isBlank()) {
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(target.ownerEmail().trim());
            if (!from.isBlank()) {
                message.setFrom(from);
            }
            message.setSubject(subject(type));
            message.setText(content(target, type, resumeId));
            mailSender.send(message);
        } catch (RuntimeException error) {
            LOGGER.warn("Failed to send notification email for resume {}", resumeId, error);
        }
    }

    private String subject(String type) {
        String action = switch (normalizeType(type)) {
            case "LIKE" -> "收到新的简历点赞";
            case "FAVORITE" -> "收到新的简历收藏";
            case "COMMENT" -> "收到新的简历评论";
            case "CONTACT_REQUEST" -> "收到联系方式查看请求";
            default -> "收到新的简历通知";
        };
        return subjectPrefix.isBlank() ? action : subjectPrefix + " | " + action;
    }

    private String content(NotificationEmailTarget target, String type, String resumeId) {
        String action = switch (normalizeType(type)) {
            case "LIKE" -> "点赞了";
            case "FAVORITE" -> "收藏了";
            case "COMMENT" -> "评论了";
            case "CONTACT_REQUEST" -> "请求查看你简历中的联系方式：";
            default -> "与你的简历发生了互动：";
        };
        return "你好，" + target.ownerName() + "：\n\n"
                + target.actorName() + " " + action + "《" + target.resumeName() + "》。\n\n"
                + "你可以登录 ResumeMate，在通知中心查看并处理。\n"
                + "打开分享页面：" + publicBaseUrl + "/share/resumes/" + resumeId + "\n\n"
                + "这是一封系统通知邮件，请勿直接回复。";
    }

    private String normalizeType(String value) {
        String text = clean(value).toUpperCase();
        return switch (text) {
            case "LIKE", "FAVORITE", "COMMENT", "CONTACT_REQUEST" -> text;
            default -> "COMMUNITY";
        };
    }

    private String normalizeBaseUrl(String value) {
        String text = clean(value).replaceAll("/+$", "");
        return text.isBlank() ? "http://localhost:5173" : text;
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
