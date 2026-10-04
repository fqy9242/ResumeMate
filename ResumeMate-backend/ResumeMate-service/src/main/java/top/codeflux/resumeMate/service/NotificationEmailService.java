package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.persistence.NotificationRepository;
import top.codeflux.resumeMate.persistence.NotificationRepository.NotificationEmailTarget;
import top.codeflux.resumeMate.persistence.NotificationRepository.ResumeGenerationEmailTarget;
import top.codeflux.resumeMate.service.storage.ResumeStorageRouter;

@Service
public class NotificationEmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationEmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationRepository notificationRepository;
    private final ResumeStorageRouter resumeStorageRouter;
    private final boolean emailConfigured;
    private final String from;
    private final String subjectPrefix;
    private final String publicBaseUrl;

    public NotificationEmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationRepository notificationRepository,
            ResumeStorageRouter resumeStorageRouter,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${resumemate.share.public-base-url:}") String publicBaseUrl
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.notificationRepository = notificationRepository;
        this.resumeStorageRouter = resumeStorageRouter;
        this.emailConfigured = !clean(mailHost).isBlank();
        this.from = clean(mailUsername);
        this.subjectPrefix = "ResumeMate";
        this.publicBaseUrl = normalizeBaseUrl(publicBaseUrl);
    }

    @Async
    public void sendNotificationEmail(String resumeId, String actorUserId, String type) {
        if (!emailConfigured) {
            return;
        }
        try {
            JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
            if (mailSender == null) {
                LOGGER.warn("Email notification is enabled, but no mail sender is available");
                return;
            }
            NotificationEmailTarget target = notificationRepository.findEmailTarget(resumeId, actorUserId).orElse(null);
            if (target == null || clean(target.ownerEmail()).isBlank()) {
                return;
            }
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

    @Async
    public void sendResumeGenerationEmail(String userId, String resumeId, String targetRole) {
        if (!emailConfigured) {
            return;
        }
        try {
            JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
            if (mailSender == null) {
                LOGGER.warn("Email notification is enabled, but no mail sender is available");
                return;
            }
            ResumeGenerationEmailTarget target = notificationRepository.findResumeGenerationEmailTarget(userId, resumeId).orElse(null);
            if (target == null || clean(target.ownerEmail()).isBlank()) {
                return;
            }
            byte[] pdf = resumeStorageRouter.read(target.storageKey());
            if (pdf == null || pdf.length == 0) {
                LOGGER.warn("Resume generation email skipped because PDF is empty: {}", resumeId);
                return;
            }
            var message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(target.ownerEmail().trim());
            if (!from.isBlank()) {
                helper.setFrom(from);
            }
            helper.setSubject(subjectPrefix.isBlank() ? "简历生成完成" : subjectPrefix + " | 简历生成完成");
            helper.setText(
                    "你好，" + target.ownerName() + "：\n\n"
                            + "你的“" + (targetRole == null || targetRole.isBlank() ? "目标岗位" : targetRole) + "”简历已经生成完成。\n\n"
                            + "请登录 ResumeMate，在“我的简历”中查看、预览和下载。\n"
                            + publicBaseUrl + "/resumes\n\n"
                            + "这是一封系统通知邮件，请勿直接回复。"
            );
            helper.addAttachment(target.fileName(), new ByteArrayResource(pdf), target.contentType());
            mailSender.send(message);
        } catch (Exception error) {
            LOGGER.warn("Failed to send resume generation email for task result {}", resumeId, error);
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
