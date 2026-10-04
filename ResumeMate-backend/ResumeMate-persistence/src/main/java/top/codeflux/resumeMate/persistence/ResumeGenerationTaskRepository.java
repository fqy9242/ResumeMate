package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.AiModels.GenerateResumeRequest;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationAnswer;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationRecovery;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationTask;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.Row;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ResumeGenerationTaskRepository {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final TypeReference<List<ResumeGenerationAnswer>> ANSWERS_TYPE = new TypeReference<>() {
    };

    private final MybatisPlusTemplate sql;

    public ResumeGenerationTaskRepository(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    public ResumeGenerationTask create(String id, GenerateResumeRequest request) {
        String userId = CurrentUserContext.requiredUserId();
        sql.update(
                """
                        INSERT INTO resume_generation_task
                            (id, user_id, status, stage, progress, message, error_message, resume_id,
                             template_title, target_role, answers_json)
                        VALUES (?, ?, 'QUEUED', 'content', 0, ?, '', '', ?, ?, ?)
                        """,
                id,
                userId,
                "生成任务已提交，等待后台处理。",
                request == null ? "" : request.templateTitle(),
                request == null ? "" : request.targetRole(),
                JsonSupport.write(request == null || request.answers() == null ? List.of() : request.answers())
        );
        return findById(id).orElseThrow(() -> new IllegalStateException("简历生成任务创建失败"));
    }

    public Optional<ResumeGenerationTask> findById(String id) {
        return sql.query(
                """
                        SELECT id, status, stage, progress, message, error_message, resume_id,
                               template_title, target_role, answers_json, created_at, updated_at
                        FROM resume_generation_task
                        WHERE id = ? AND user_id = ?
                        """,
                (rs, rowNum) -> map(rs),
                id,
                CurrentUserContext.requiredUserId()
        ).stream().findFirst();
    }

    public List<ResumeGenerationTask> findRecent(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        return sql.query(
                """
                        SELECT id, status, stage, progress, message, error_message, resume_id,
                               template_title, target_role, answers_json, created_at, updated_at
                        FROM resume_generation_task
                        WHERE user_id = ?
                        ORDER BY CASE WHEN status IN ('QUEUED', 'PROCESSING') THEN 0 ELSE 1 END,
                                 created_at DESC
                        LIMIT """ + " " + safeLimit,
                (rs, rowNum) -> map(rs),
                CurrentUserContext.requiredUserId()
        );
    }

    public List<ResumeGenerationRecovery> recoverInterruptedTasks() {
        List<ResumeGenerationRecovery> tasks = sql.query(
                """
                        SELECT id, user_id
                        FROM resume_generation_task
                        WHERE status IN ('QUEUED', 'PROCESSING')
                        ORDER BY updated_at ASC
                        """,
                (rs, rowNum) -> new ResumeGenerationRecovery(
                        rs.getString("id"),
                        rs.getString("user_id")
                )
        );
        for (ResumeGenerationRecovery task : tasks) {
            sql.update(
                    """
                            UPDATE resume_generation_task
                            SET status = 'QUEUED',
                                stage = CASE WHEN resume_id <> '' THEN 'review' ELSE 'content' END,
                                progress = CASE WHEN resume_id <> '' THEN 92 ELSE 0 END,
                                message = ?, error_message = '', updated_at = CURRENT_TIMESTAMP
                            WHERE id = ? AND user_id = ? AND status IN ('QUEUED', 'PROCESSING')
                            """,
                    "服务重启后已自动恢复任务，等待后台继续处理。",
                    task.taskId(),
                    task.userId()
            );
        }
        return tasks;
    }

    public boolean claimForProcessing(String id, String userId) {
        return sql.update(
                """
                        UPDATE resume_generation_task
                        SET status = 'PROCESSING',
                            stage = CASE WHEN resume_id <> '' THEN 'review' ELSE 'content' END,
                            progress = CASE WHEN resume_id <> '' THEN 92 ELSE 3 END,
                            message = ?, error_message = '', updated_at = CURRENT_TIMESTAMP
                        WHERE id = ? AND user_id = ? AND status = 'QUEUED'
                        """,
                "后台任务已开始，正在分析你的简历资料。",
                id,
                userId
        ) > 0;
    }

    public void updateProgress(
            String id,
            String status,
            String stage,
            int progress,
            String message,
            String error,
            String resumeId
    ) {
        sql.update(
                """
                        UPDATE resume_generation_task
                        SET status = ?, stage = ?, progress = ?, message = ?, error_message = ?, resume_id = ?,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = ? AND user_id = ?
                        """,
                status,
                stage,
                Math.max(0, Math.min(100, progress)),
                message == null ? "" : message,
                error == null ? "" : error,
                resumeId == null ? "" : resumeId,
                id,
                CurrentUserContext.requiredUserId()
        );
    }

    private ResumeGenerationTask map(Row rs) {
        return new ResumeGenerationTask(
                rs.getString("id"),
                rs.getString("status"),
                rs.getString("stage"),
                rs.getInt("progress"),
                rs.getString("message"),
                rs.getString("error_message"),
                rs.getString("resume_id"),
                rs.getString("template_title"),
                rs.getString("target_role"),
                JsonSupport.read(rs.getString("answers_json"), ANSWERS_TYPE, List.of()),
                format(rs.getDateTime("created_at")),
                format(rs.getDateTime("updated_at"))
        );
    }

    private String format(LocalDateTime value) {
        return value == null ? "" : value.format(TIME_FORMATTER);
    }
}
