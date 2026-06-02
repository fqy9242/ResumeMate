package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ResumeDocumentRepository {

    private static final TypeReference<ResumeDocumentData> RESUME_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<ResumeReview> REVIEW_TYPE = new TypeReference<>() {
    };
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final JdbcTemplate jdbcTemplate;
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
            format(rs.getTimestamp("created_at")),
            format(rs.getTimestamp("updated_at")),
            JsonSupport.read(rs.getString("resume_json"), RESUME_TYPE, null)
    );

    public ResumeDocumentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ResumeArchive> findAll() {
        String userId = CurrentUserContext.requiredUserId();
        return jdbcTemplate.query(
                """
                        SELECT id, name, position, template_title, file_name, storage_type, storage_key, file_url,
                               public_visible, source_type, content_type, review_json, resume_json, created_at, updated_at
                        FROM resume_document
                        WHERE user_id = ?
                        ORDER BY updated_at DESC
                        """,
                rowMapper,
                userId
        );
    }

    public Optional<ResumeArchive> findById(String id) {
        String userId = CurrentUserContext.requiredUserId();
        return jdbcTemplate.query(
                """
                        SELECT id, name, position, template_title, file_name, storage_type, storage_key, file_url,
                               public_visible, source_type, content_type, review_json, resume_json, created_at, updated_at
                        FROM resume_document
                        WHERE id = ? AND user_id = ?
                        """,
                rowMapper,
                id,
                userId
        ).stream().findFirst();
    }

    public Optional<ResumeArchive> findPublicById(String id) {
        return jdbcTemplate.query(
                """
                        SELECT id, name, position, template_title, file_name, storage_type, storage_key, file_url,
                               public_visible, source_type, content_type, review_json, resume_json, created_at, updated_at
                        FROM resume_document
                        WHERE id = ? AND public_visible = 1
                        """,
                rowMapper,
                id
        ).stream().findFirst();
    }

    public ResumeArchive save(ResumeArchive archive) {
        String userId = CurrentUserContext.requiredUserId();
        int updated = jdbcTemplate.update(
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
            jdbcTemplate.update(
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
        jdbcTemplate.update(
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
        return jdbcTemplate.query(
                "SELECT raw_text FROM resume_document WHERE id = ? AND user_id = ?",
                (rs, rowNum) -> rs.getString("raw_text") == null ? "" : rs.getString("raw_text"),
                id,
                CurrentUserContext.requiredUserId()
        ).stream().findFirst();
    }

    public ResumeArchive updateReview(String id, ResumeReview review) {
        jdbcTemplate.update(
                "UPDATE resume_document SET review_json = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND user_id = ?",
                JsonSupport.write(review),
                id,
                CurrentUserContext.requiredUserId()
        );
        return findById(id).orElseThrow(() -> new IllegalArgumentException("简历不存在: " + id));
    }

    public void delete(String id) {
        jdbcTemplate.update("DELETE FROM resume_document WHERE id = ? AND user_id = ?", id, CurrentUserContext.requiredUserId());
    }

    private String format(Timestamp timestamp) {
        return timestamp == null ? "" : timestamp.toLocalDateTime().format(TIME_FORMATTER);
    }

    private String sourceTypeOf(ResumeArchive archive) {
        return archive.sourceType() == null || archive.sourceType().isBlank() ? "generated" : archive.sourceType();
    }

    private String contentTypeOf(ResumeArchive archive) {
        return archive.contentType() == null || archive.contentType().isBlank() ? "application/pdf" : archive.contentType();
    }
}
