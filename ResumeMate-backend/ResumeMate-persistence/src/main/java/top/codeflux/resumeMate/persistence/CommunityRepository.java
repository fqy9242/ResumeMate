package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityComment;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityResume;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.Row;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Repository
@DependsOn("databaseSchemaInitializer")
public class CommunityRepository {

    private static final TypeReference<ResumeDocumentData> RESUME_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<ResumeReview> REVIEW_TYPE = new TypeReference<>() {
    };
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MybatisPlusTemplate sql;

    public CommunityRepository(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    public List<CommunityResume> findPublicResumes() {
        String userId = CurrentUserContext.requiredUserId();
        return sql.query(
                publicResumeSql("""
                        WHERE rd.public_visible = 1 AND rd.user_id <> ?
                        ORDER BY rd.updated_at DESC
                        """),
                (rs, rowNum) -> mapResume(rs, List.of()),
                userId,
                userId,
                userId
        );
    }

    public CommunityResume findPublicResumeById(String resumeId) {
        String userId = CurrentUserContext.requiredUserId();
        CommunityResume resume = sql.query(
                publicResumeSql("""
                        WHERE rd.id = ? AND rd.public_visible = 1
                        """),
                (rs, rowNum) -> mapResume(rs, List.of()),
                userId,
                userId,
                resumeId
        ).stream().findFirst().orElseThrow(() -> new IllegalArgumentException("该简历未公开或不存在"));
        return withComments(resume);
    }

    @Transactional
    public CommunityReactionChange toggleReaction(String resumeId, String reactionType) {
        String type = normalizeReactionType(reactionType);
        String userId = CurrentUserContext.requiredUserId();
        ensurePublicResume(resumeId);
        Integer count = sql.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM community_resume_reaction
                        WHERE resume_id = ? AND user_id = ? AND reaction_type = ?
                        """,
                Integer.class,
                resumeId,
                userId,
                type
        );
        boolean created = false;
        if (count != null && count > 0) {
            sql.update(
                    """
                            DELETE FROM community_resume_reaction
                            WHERE resume_id = ? AND user_id = ? AND reaction_type = ?
                            """,
                    resumeId,
                    userId,
                    type
            );
        } else {
            sql.update(
                    """
                            INSERT INTO community_resume_reaction (resume_id, user_id, reaction_type)
                            VALUES (?, ?, ?)
                            """,
                    resumeId,
                    userId,
                    type
            );
            created = true;
        }
        return new CommunityReactionChange(findPublicResumeById(resumeId), created);
    }

    @Transactional
    public CommunityCommentChange addComment(String resumeId, String content) {
        String userId = CurrentUserContext.requiredUserId();
        ensurePublicResume(resumeId);
        String text = clean(content);
        if (text.isBlank()) {
            throw new IllegalArgumentException("评论内容不能为空");
        }
        if (text.length() > 1000) {
            throw new IllegalArgumentException("评论内容不能超过 1000 字");
        }
        String commentId = "comment-" + UUID.randomUUID();
        sql.update(
                """
                        INSERT INTO community_resume_comment (id, resume_id, user_id, content)
                        VALUES (?, ?, ?, ?)
                        """,
                commentId,
                resumeId,
                userId,
                text
        );
        return new CommunityCommentChange(findPublicResumeById(resumeId), commentId);
    }

    public List<CommunityComment> findComments(String resumeId) {
        return sql.query(
                """
                        SELECT c.id, c.resume_id, c.user_id, COALESCE(u.username, '已注销用户') AS username,
                               c.content, c.created_at, c.updated_at
                        FROM community_resume_comment c
                        LEFT JOIN app_user u ON u.id = c.user_id
                        WHERE c.resume_id = ?
                        ORDER BY c.created_at ASC
                        """,
                (rs, rowNum) -> new CommunityComment(
                        rs.getString("id"),
                        rs.getString("resume_id"),
                        rs.getString("user_id"),
                        rs.getString("username"),
                        rs.getString("content"),
                        format(rs.getDateTime("created_at")),
                        format(rs.getDateTime("updated_at"))
                ),
                resumeId
        );
    }

    public void deleteForResume(String resumeId) {
        sql.update("DELETE FROM community_resume_comment WHERE resume_id = ?", resumeId);
        sql.update("DELETE FROM community_resume_reaction WHERE resume_id = ?", resumeId);
    }

    public record CommunityReactionChange(CommunityResume resume, boolean created) {
    }

    public record CommunityCommentChange(CommunityResume resume, String commentId) {
    }

    private CommunityResume withComments(CommunityResume resume) {
        return new CommunityResume(
                resume.id(),
                resume.name(),
                resume.position(),
                resume.templateTitle(),
                resume.fileName(),
                resume.fileUrl(),
                resume.publicVisible(),
                resume.sourceType(),
                resume.contentType(),
                resume.review(),
                resume.createdAt(),
                resume.updatedAt(),
                resume.resume(),
                resume.ownerId(),
                resume.ownerName(),
                resume.likeCount(),
                resume.favoriteCount(),
                resume.commentCount(),
                resume.liked(),
                resume.favorited(),
                findComments(resume.id())
        );
    }

    private CommunityResume mapResume(Row rs, List<CommunityComment> comments) {
        return new CommunityResume(
                rs.getString("id"),
                rs.getString("name"),
                rs.getString("position"),
                rs.getString("template_title"),
                rs.getString("file_name"),
                rs.getString("file_url"),
                rs.getBoolean("public_visible"),
                rs.getString("source_type"),
                rs.getString("content_type"),
                JsonSupport.read(rs.getString("review_json"), REVIEW_TYPE, null),
                format(rs.getDateTime("created_at")),
                format(rs.getDateTime("updated_at")),
                JsonSupport.read(rs.getString("resume_json"), RESUME_TYPE, null),
                rs.getString("owner_id"),
                rs.getString("owner_name"),
                rs.getInt("like_count"),
                rs.getInt("favorite_count"),
                rs.getInt("comment_count"),
                rs.getBoolean("liked"),
                rs.getBoolean("favorited"),
                comments
        );
    }

    private void ensurePublicResume(String resumeId) {
        Integer count = sql.queryForObject(
                "SELECT COUNT(*) FROM resume_document WHERE id = ? AND public_visible = 1 FOR UPDATE",
                Integer.class,
                resumeId
        );
        if (count == null || count == 0) {
            throw new IllegalArgumentException("该简历未公开或不存在");
        }
    }

    private String publicResumeSql(String tail) {
        return """
                SELECT rd.id, rd.name, rd.position, rd.template_title, rd.file_name, rd.file_url,
                       rd.public_visible, rd.source_type, rd.content_type, rd.review_json, rd.resume_json,
                       rd.created_at, rd.updated_at, rd.user_id AS owner_id,
                       COALESCE(owner.username, '已注销用户') AS owner_name,
                       COALESCE(stats.like_count, 0) AS like_count,
                       COALESCE(stats.favorite_count, 0) AS favorite_count,
                       COALESCE(comment_stats.comment_count, 0) AS comment_count,
                       CASE WHEN my_like.resume_id IS NULL THEN 0 ELSE 1 END AS liked,
                       CASE WHEN my_favorite.resume_id IS NULL THEN 0 ELSE 1 END AS favorited
                FROM resume_document rd
                LEFT JOIN app_user owner ON owner.id = rd.user_id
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
                LEFT JOIN community_resume_reaction my_like
                       ON my_like.resume_id = rd.id AND my_like.user_id = ? AND my_like.reaction_type = 'LIKE'
                LEFT JOIN community_resume_reaction my_favorite
                       ON my_favorite.resume_id = rd.id AND my_favorite.user_id = ? AND my_favorite.reaction_type = 'FAVORITE'
                """ + tail;
    }

    private String normalizeReactionType(String value) {
        String text = clean(value).toUpperCase();
        if ("LIKE".equals(text) || "FAVORITE".equals(text)) {
            return text;
        }
        throw new IllegalArgumentException("不支持的互动类型");
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String format(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(TIME_FORMATTER);
    }
}
