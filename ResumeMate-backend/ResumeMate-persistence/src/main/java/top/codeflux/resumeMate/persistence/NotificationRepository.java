package top.codeflux.resumeMate.persistence;

import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.ResumeModels.NotificationItem;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.Row;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@DependsOn("databaseSchemaInitializer")
public class NotificationRepository {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MybatisPlusTemplate sql;

    public NotificationRepository(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    public List<NotificationItem> findMine() {
        return sql.query(
                """
                        SELECT id, notification_type, title, content, resume_id, resume_name,
                               actor_name, read_flag, created_at
                        FROM app_notification
                        WHERE user_id = ?
                        ORDER BY read_flag ASC, created_at DESC
                        LIMIT 50
                        """,
                (rs, rowNum) -> mapNotification(rs),
                CurrentUserContext.requiredUserId()
        );
    }

    public int unreadCount() {
        Integer count = sql.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM app_notification
                        WHERE user_id = ? AND read_flag = 0
                        """,
                Integer.class,
                CurrentUserContext.requiredUserId()
        );
        return count == null ? 0 : count;
    }

    public void markAllRead() {
        sql.update(
                """
                        UPDATE app_notification
                        SET read_flag = 1
                        WHERE user_id = ? AND read_flag = 0
                        """,
                CurrentUserContext.requiredUserId()
        );
    }

    public void markRead(String notificationId) {
        sql.update(
                "UPDATE app_notification SET read_flag = 1 WHERE id = ? AND user_id = ?",
                notificationId,
                CurrentUserContext.requiredUserId()
        );
    }

    public String createCommunityNotification(String resumeId, String actorUserId, String type) {
        CommunityTarget target = findCommunityTarget(resumeId, actorUserId);
        if (target == null || target.ownerId() == null || target.ownerId().equals(actorUserId)) {
            return "";
        }

        NotificationText text = notificationText(type, target.actorName(), target.resumeName());
        sql.update(
                """
                        INSERT INTO app_notification
                            (id, user_id, actor_user_id, actor_name, resume_id, resume_name,
                             notification_type, title, content)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                "notice-" + UUID.randomUUID(),
                target.ownerId(),
                actorUserId,
                target.actorName(),
                resumeId,
                target.resumeName(),
                normalizeType(type),
                text.title(),
                text.content()
        );
        return target.ownerId();
    }

    public Optional<NotificationEmailTarget> findEmailTarget(String resumeId, String actorUserId) {
        return sql.query(
                """
                        SELECT COALESCE(profile.email, '') AS owner_email,
                               COALESCE(owner.username, '用户') AS owner_name,
                               COALESCE(actor.username, '用户') AS actor_name,
                               COALESCE(rd.name, '公开简历') AS resume_name
                        FROM resume_document rd
                        LEFT JOIN app_user owner ON owner.id = rd.user_id
                        LEFT JOIN app_user actor ON actor.id = ?
                        LEFT JOIN personal_profile profile ON profile.user_id = rd.user_id
                        WHERE rd.id = ? AND rd.public_visible = 1 AND rd.user_id <> ?
                        """,
                (rs, rowNum) -> new NotificationEmailTarget(
                        rs.getString("owner_email"),
                        fallback(rs.getString("owner_name"), "用户"),
                        fallback(rs.getString("actor_name"), "用户"),
                        fallback(rs.getString("resume_name"), "公开简历")
                ),
                actorUserId,
                resumeId,
                actorUserId
                ).stream().findFirst();
    }

    public Optional<ResumeGenerationEmailTarget> findResumeGenerationEmailTarget(String userId, String resumeId) {
        return sql.query(
                """
                        SELECT COALESCE(profile.email, '') AS owner_email,
                               COALESCE(owner.username, '用户') AS owner_name,
                               rd.file_name, rd.storage_key, rd.content_type
                        FROM app_user owner
                        LEFT JOIN personal_profile profile ON profile.user_id = owner.id
                        INNER JOIN resume_document rd ON rd.user_id = owner.id AND rd.id = ?
                        WHERE owner.id = ?
                        """,
                (rs, rowNum) -> new ResumeGenerationEmailTarget(
                        fallback(rs.getString("owner_email"), ""),
                        fallback(rs.getString("owner_name"), "用户"),
                        fallback(rs.getString("file_name"), "resume.pdf"),
                        fallback(rs.getString("storage_key"), ""),
                        fallback(rs.getString("content_type"), "application/pdf")
                ),
                resumeId,
                userId
        ).stream().findFirst();
    }

    public void deleteForResume(String resumeId) {
        sql.update("DELETE FROM app_notification WHERE resume_id = ?", resumeId);
    }

    private CommunityTarget findCommunityTarget(String resumeId, String actorUserId) {
        return sql.query(
                """
                        SELECT rd.user_id AS owner_id, rd.name AS resume_name,
                               COALESCE(actor.username, '用户') AS actor_name
                        FROM resume_document rd
                        LEFT JOIN app_user actor ON actor.id = ?
                        WHERE rd.id = ? AND rd.public_visible = 1
                        """,
                (rs, rowNum) -> new CommunityTarget(
                        rs.getString("owner_id"),
                        fallback(rs.getString("resume_name"), "公开简历"),
                        fallback(rs.getString("actor_name"), "用户")
                ),
                actorUserId,
                resumeId
        ).stream().findFirst().orElse(null);
    }

    private NotificationItem mapNotification(Row rs) {
        return new NotificationItem(
                rs.getString("id"),
                rs.getString("notification_type"),
                rs.getString("title"),
                rs.getString("content"),
                rs.getString("resume_id"),
                rs.getString("resume_name"),
                rs.getString("actor_name"),
                rs.getBoolean("read_flag"),
                format(rs.getDateTime("created_at"))
        );
    }

    private NotificationText notificationText(String type, String actorName, String resumeName) {
        String normalized = normalizeType(type);
        if ("LIKE".equals(normalized)) {
            return new NotificationText("新的点赞", actorName + " 点赞了你的简历《" + resumeName + "》");
        }
        if ("FAVORITE".equals(normalized)) {
            return new NotificationText("新的收藏", actorName + " 收藏了你的简历《" + resumeName + "》");
        }
        if ("COMMENT".equals(normalized)) {
            return new NotificationText("新的评论", actorName + " 评论了你的简历《" + resumeName + "》");
        }
        if ("CONTACT_REQUEST".equals(normalized)) {
            return new NotificationText("联系方式查看请求", actorName + " 请求查看你的简历《" + resumeName + "》中的联系方式");
        }
        return new NotificationText("新的提醒", actorName + " 与你的简历《" + resumeName + "》发生了互动");
    }

    private String normalizeType(String value) {
        String text = value == null ? "" : value.trim().toUpperCase();
        return switch (text) {
            case "LIKE", "FAVORITE", "COMMENT", "CONTACT_REQUEST" -> text;
            default -> "COMMUNITY";
        };
    }

    private String fallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String format(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(TIME_FORMATTER);
    }

    private record CommunityTarget(String ownerId, String resumeName, String actorName) {
    }

    public record NotificationEmailTarget(String ownerEmail, String ownerName, String actorName, String resumeName) {
    }

    public record ResumeGenerationEmailTarget(
            String ownerEmail,
            String ownerName,
            String fileName,
            String storageKey,
            String contentType
    ) {
    }

    private record NotificationText(String title, String content) {
    }
}
