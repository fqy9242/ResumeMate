package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.Row;

import java.time.LocalDateTime;
import java.util.List;

@Repository
@DependsOn("databaseSchemaInitializer")
public class DashboardAnalyticsRepository {

    private static final TypeReference<ResumeReview> REVIEW_TYPE = new TypeReference<>() {
    };

    private final MybatisPlusTemplate sql;

    public DashboardAnalyticsRepository(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    public List<ResumeFact> findResumeFacts(LocalDateTime from, LocalDateTime toExclusive) {
        return sql.query(
                """
                        SELECT rd.id, rd.name, rd.position, rd.template_title, rd.source_type,
                               rd.public_visible, rd.view_count, rd.review_json, rd.created_at, rd.updated_at,
                               (SELECT COUNT(*)
                                FROM community_resume_reaction reaction
                                WHERE reaction.resume_id = rd.id) AS reaction_count,
                               (SELECT COUNT(*)
                                FROM community_resume_comment comment
                                WHERE comment.resume_id = rd.id) AS comment_count
                        FROM resume_document rd
                        WHERE rd.user_id = ?
                          AND rd.created_at >= ?
                          AND rd.created_at < ?
                        ORDER BY rd.created_at ASC
                        """,
                (row, rowNum) -> mapResumeFact(row),
                CurrentUserContext.requiredUserId(),
                from,
                toExclusive
        );
    }

    public List<TaskFact> findTaskFacts(LocalDateTime from, LocalDateTime toExclusive) {
        return sql.query(
                """
                        SELECT id, status, stage, progress, resume_id, template_title, target_role,
                               created_at, updated_at
                        FROM resume_generation_task
                        WHERE user_id = ?
                          AND created_at >= ?
                          AND created_at < ?
                        ORDER BY created_at ASC
                        """,
                (row, rowNum) -> new TaskFact(
                        row.getString("id"),
                        row.getString("status"),
                        row.getString("stage"),
                        row.getInt("progress"),
                        row.getString("resume_id"),
                        row.getString("template_title"),
                        row.getString("target_role"),
                        row.getDateTime("created_at"),
                        row.getDateTime("updated_at")
                ),
                CurrentUserContext.requiredUserId(),
                from,
                toExclusive
        );
    }

    private ResumeFact mapResumeFact(Row row) {
        ResumeReview review = JsonSupport.read(row.getString("review_json"), REVIEW_TYPE, null);
        return new ResumeFact(
                row.getString("id"),
                row.getString("name"),
                row.getString("position"),
                row.getString("template_title"),
                row.getString("source_type"),
                row.getBoolean("public_visible"),
                row.getInt("view_count"),
                review == null ? null : review.score(),
                row.getInt("reaction_count"),
                row.getInt("comment_count"),
                row.getDateTime("created_at"),
                row.getDateTime("updated_at")
        );
    }

    public record ResumeFact(
            String id,
            String name,
            String position,
            String templateTitle,
            String sourceType,
            boolean publicVisible,
            int viewCount,
            Integer score,
            int reactionCount,
            int commentCount,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record TaskFact(
            String id,
            String status,
            String stage,
            int progress,
            String resumeId,
            String templateTitle,
            String targetRole,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }
}
