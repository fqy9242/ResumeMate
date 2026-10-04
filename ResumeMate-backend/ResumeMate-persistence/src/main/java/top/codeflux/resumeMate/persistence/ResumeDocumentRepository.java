package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.RowMapper;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ResumeDocumentRepository {

    public record PendingReview(String resumeId, String userId) {
    }

    private static final TypeReference<ResumeDocumentData> RESUME_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<ResumeReview> REVIEW_TYPE = new TypeReference<>() {
    };
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MybatisPlusTemplate sql;
    private final NotificationRepository notificationRepository;
    private final RowMapper<ResumeArchive> rowMapper = (rs, rowNum) -> new ResumeArchive(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("position"),
            rs.getString("template_title"),
            rs.getString("file_name"),
            rs.getString("storage_type"),
            rs.getString("storage_key"),
            rs.getString("file_url"),
            rs.getBoolean("public_visible"),
            rs.getString("source_type"),
            rs.getString("content_type"),
            JsonSupport.read(rs.getString("review_json"), REVIEW_TYPE, null),
            format(rs.getDateTime("created_at")),
            format(rs.getDateTime("updated_at")),
            JsonSupport.read(rs.getString("resume_json"), RESUME_TYPE, null),
            rs.getInt("view_count"),
            rs.getInt("like_count"),
            rs.getInt("favorite_count"),
            rs.getInt("comment_count")
    );

    public ResumeDocumentRepository(MybatisPlusTemplate sql, NotificationRepository notificationRepository) {
        this.sql = sql;
        this.notificationRepository = notificationRepository;
    }

    public List<ResumeArchive> findAll() {
        String userId = CurrentUserContext.requiredUserId();
        return sql.query(
                """
                        SELECT rd.id, rd.name, rd.position, rd.template_title, rd.file_name, rd.storage_type,
                               rd.storage_key, rd.file_url, rd.public_visible, rd.view_count, rd.source_type,
                               rd.content_type, rd.review_json, rd.resume_json, rd.created_at, rd.updated_at,
                               COALESCE(stats.like_count, 0) AS like_count,
                               COALESCE(stats.favorite_count, 0) AS favorite_count,
                               COALESCE(comment_stats.comment_count, 0) AS comment_count
                        FROM resume_document rd
                        LEFT JOIN (
                            SELECT resume_id,
                                   SUM(CASE WHEN reaction_type = 'LIKE' THEN 1 ELSE 0 END) AS like_count,
                                   SUM(CASE WHEN reaction_type = 'FAVORITE' THEN 1 ELSE 0 END) AS favorite_count
                            FROM community_resume_reaction
                            GROUP BY resume_id
                        ) stats ON stats.resume_id = rd.id
                        LEFT JOIN (
                            SELECT resume_id, COUNT(*) AS comment_count
                            FROM community_resume_comment
                            GROUP BY resume_id
                        ) comment_stats ON comment_stats.resume_id = rd.id
                        WHERE rd.user_id = ?
                        ORDER BY rd.updated_at DESC
                        """,
                rowMapper,
                userId
        );
    }

    public Optional<ResumeArchive> findById(String id) {
        String userId = CurrentUserContext.requiredUserId();
        return sql.query(
                """
                        SELECT rd.id, rd.name, rd.position, rd.template_title, rd.file_name, rd.storage_type,
                               rd.storage_key, rd.file_url, rd.public_visible, rd.view_count, rd.source_type,
                               rd.content_type, rd.review_json, rd.resume_json, rd.created_at, rd.updated_at,
                               COALESCE(stats.like_count, 0) AS like_count,
                               COALESCE(stats.favorite_count, 0) AS favorite_count,
                               COALESCE(comment_stats.comment_count, 0) AS comment_count
                        FROM resume_document rd
                        LEFT JOIN (
                            SELECT resume_id,
                                   SUM(CASE WHEN reaction_type = 'LIKE' THEN 1 ELSE 0 END) AS like_count,
                                   SUM(CASE WHEN reaction_type = 'FAVORITE' THEN 1 ELSE 0 END) AS favorite_count
                            FROM community_resume_reaction
                            GROUP BY resume_id
                        ) stats ON stats.resume_id = rd.id
                        LEFT JOIN (
                            SELECT resume_id, COUNT(*) AS comment_count
                            FROM community_resume_comment
                            GROUP BY resume_id
                        ) comment_stats ON comment_stats.resume_id = rd.id
                        WHERE rd.id = ? AND rd.user_id = ?
                        """,
                rowMapper,
                id,
                userId
        ).stream().findFirst();
    }

    public Optional<ResumeArchive> findPublicById(String id) {
        return sql.query(
                """
                        SELECT rd.id, rd.name, rd.position, rd.template_title, rd.file_name, rd.storage_type,
                               rd.storage_key, rd.file_url, rd.public_visible, rd.view_count, rd.source_type,
                               rd.content_type, rd.review_json, rd.resume_json, rd.created_at, rd.updated_at,
                               COALESCE(stats.like_count, 0) AS like_count,
                               COALESCE(stats.favorite_count, 0) AS favorite_count,
                               COALESCE(comment_stats.comment_count, 0) AS comment_count
                        FROM resume_document rd
                        LEFT JOIN (
                            SELECT resume_id,
                                   SUM(CASE WHEN reaction_type = 'LIKE' THEN 1 ELSE 0 END) AS like_count,
                                   SUM(CASE WHEN reaction_type = 'FAVORITE' THEN 1 ELSE 0 END) AS favorite_count
                            FROM community_resume_reaction
                            GROUP BY resume_id
                        ) stats ON stats.resume_id = rd.id
                        LEFT JOIN (
                            SELECT resume_id, COUNT(*) AS comment_count
                            FROM community_resume_comment
                            GROUP BY resume_id
                        ) comment_stats ON comment_stats.resume_id = rd.id
                        WHERE rd.id = ? AND rd.public_visible = 1
                        """,
                rowMapper,
                id
        ).stream().findFirst();
    }

    public ResumeArchive save(ResumeArchive archive) {
        String userId = CurrentUserContext.requiredUserId();
        int updated = sql.update(
                """
                        UPDATE resume_document
                        SET name = ?, position = ?, template_title = ?, file_name = ?, storage_type = ?,
                            storage_key = ?, file_url = ?, public_visible = ?, source_type = ?, content_type = ?,
                            review_json = ?, resume_json = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ? AND user_id = ?
                        """,
                archive.name(),
                archive.position(),
                archive.templateTitle(),
                archive.fileName(),
                archive.storageType(),
                archive.storageKey(),
                archive.fileUrl(),
                Boolean.TRUE.equals(archive.publicVisible()),
                sourceTypeOf(archive),
                contentTypeOf(archive),
                JsonSupport.write(archive.review()),
                JsonSupport.write(archive.resume()),
                archive.id(),
                userId
        );
        if (updated == 0) {
            sql.update(
                    """
                            INSERT INTO resume_document
                                (id, user_id, name, position, template_title, file_name, storage_type, storage_key, file_url,
                                 public_visible, source_type, content_type, review_json, resume_json)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    archive.id(),
                    userId,
                    archive.name(),
                    archive.position(),
                    archive.templateTitle(),
                    archive.fileName(),
                    archive.storageType(),
                    archive.storageKey(),
                    archive.fileUrl(),
                    Boolean.TRUE.equals(archive.publicVisible()),
                    sourceTypeOf(archive),
                    contentTypeOf(archive),
                    JsonSupport.write(archive.review()),
                    JsonSupport.write(archive.resume())
            );
        }
        return findById(archive.id()).orElse(archive);
    }

    public ResumeArchive saveUploaded(ResumeArchive archive, String rawText) {
        String userId = CurrentUserContext.requiredUserId();
        sql.update(
                """
                        INSERT INTO resume_document
                            (id, user_id, name, position, template_title, file_name, storage_type, storage_key, file_url,
                             public_visible, source_type, content_type, raw_text, review_json, resume_json)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                archive.id(),
                userId,
                archive.name(),
                archive.position(),
                archive.templateTitle(),
                archive.fileName(),
                archive.storageType(),
                archive.storageKey(),
                archive.fileUrl(),
                Boolean.TRUE.equals(archive.publicVisible()),
                sourceTypeOf(archive),
                contentTypeOf(archive),
                rawText == null ? "" : rawText,
                JsonSupport.write(archive.review()),
                JsonSupport.write(archive.resume())
        );
        return findById(archive.id()).orElse(archive);
    }

    public Optional<String> findRawTextById(String id) {
        return sql.query(
                "SELECT raw_text FROM resume_document WHERE id = ? AND user_id = ?",
                (rs, rowNum) -> rs.getString("raw_text") == null ? "" : rs.getString("raw_text"),
                id,
                CurrentUserContext.requiredUserId()
        ).stream().findFirst();
    }

    public Optional<String> findPublicRawTextById(String id) {
        return sql.query(
                "SELECT raw_text FROM resume_document WHERE id = ? AND public_visible = 1",
                (rs, rowNum) -> rs.getString("raw_text") == null ? "" : rs.getString("raw_text"),
                id
        ).stream().findFirst();
    }

    public ResumeArchive updateReview(String id, ResumeReview review) {
        sql.update(
                "UPDATE resume_document SET review_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND user_id = ?",
                JsonSupport.write(review),
                id,
                CurrentUserContext.requiredUserId()
        );
        return findById(id).orElseThrow(() -> new IllegalArgumentException("简历不存在: " + id));
    }

    public List<PendingReview> recoverPendingReviews(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        sql.update(
                """
                        UPDATE resume_document
                        SET review_json = JSON_SET(
                                COALESCE(review_json, JSON_OBJECT()),
                                '$.source', '评分排队中',
                                '$.headline', '服务重启后已恢复评分任务，等待后台继续处理。'
                            ),
                            updated_at = CURRENT_TIMESTAMP
                        WHERE JSON_UNQUOTE(JSON_EXTRACT(review_json, '$.source')) = '评分处理中'
                        """
        );
        return sql.query(
                """
                        SELECT id, user_id
                        FROM resume_document
                        WHERE JSON_UNQUOTE(JSON_EXTRACT(review_json, '$.source')) = '评分排队中'
                        ORDER BY updated_at ASC
                        LIMIT """ + " " + safeLimit,
                (rs, rowNum) -> new PendingReview(rs.getString("id"), rs.getString("user_id"))
        );
    }

    public boolean claimPendingReview(String id, String userId) {
        return updateReviewState(
                id,
                userId,
                "评分排队中",
                "评分处理中",
                "正在根据对应岗位分析这份简历，请稍候。"
        );
    }

    public boolean requeuePendingReview(String id, String userId) {
        return updateReviewState(
                id,
                userId,
                "评分处理中",
                "评分排队中",
                "上一次评分未完成，系统正在自动重试。"
        );
    }

    public boolean failPendingReview(String id, String userId, ResumeReview review) {
        return sql.update(
                """
                        UPDATE resume_document
                        SET review_json = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ? AND user_id = ?
                          AND JSON_UNQUOTE(JSON_EXTRACT(review_json, '$.source')) = '评分处理中'
                        """,
                JsonSupport.write(review),
                id,
                userId
        ) > 0;
    }

    private boolean updateReviewState(
            String id,
            String userId,
            String expectedSource,
            String source,
            String headline
    ) {
        return sql.update(
                """
                        UPDATE resume_document
                        SET review_json = JSON_SET(
                                COALESCE(review_json, JSON_OBJECT()),
                                '$.source', ?,
                                '$.headline', ?
                            ),
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = ? AND user_id = ?
                          AND JSON_UNQUOTE(JSON_EXTRACT(review_json, '$.source')) = ?
                        """,
                source,
                headline,
                id,
                userId,
                expectedSource
        ) > 0;
    }

    public void incrementPublicViewCount(String id) {
        sql.update(
                "UPDATE resume_document SET view_count = view_count + 1 WHERE id = ? AND public_visible = 1",
                id
        );
    }

    public void delete(String id) {
        String userId = CurrentUserContext.requiredUserId();
        Integer count = sql.queryForObject(
                "SELECT COUNT(*) FROM resume_document WHERE id = ? AND user_id = ?",
                Integer.class,
                id,
                userId
        );
        if (count == null || count == 0) {
            return;
        }
        notificationRepository.deleteForResume(id);
        sql.update("DELETE FROM community_resume_comment WHERE resume_id = ?", id);
        sql.update("DELETE FROM community_resume_reaction WHERE resume_id = ?", id);
        sql.update("DELETE FROM resume_document WHERE id = ? AND user_id = ?", id, userId);
    }

    private String format(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(TIME_FORMATTER);
    }

    private String sourceTypeOf(ResumeArchive archive) {
        return archive.sourceType() == null || archive.sourceType().isBlank() ? "generated" : archive.sourceType();
    }

    private String contentTypeOf(ResumeArchive archive) {
        return archive.contentType() == null || archive.contentType().isBlank() ? "application/pdf" : archive.contentType();
    }
}
