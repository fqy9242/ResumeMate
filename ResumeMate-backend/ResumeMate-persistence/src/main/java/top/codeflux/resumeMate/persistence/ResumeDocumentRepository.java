package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ResumeDocumentRepository {

    private static final TypeReference<ResumeDocumentData> RESUME_TYPE = new TypeReference<>() {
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
            format(rs.getTimestamp("created_at")),
            format(rs.getTimestamp("updated_at")),
            JsonSupport.read(rs.getString("resume_json"), RESUME_TYPE, null)
    );

    public ResumeDocumentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ResumeArchive> findAll() {
        return jdbcTemplate.query(
                """
                        SELECT id, name, position, template_title, file_name, storage_type, storage_key, file_url, public_visible,
                               resume_json, created_at, updated_at
                        FROM resume_document
                        ORDER BY updated_at DESC
                        """,
                rowMapper
        );
    }

    public Optional<ResumeArchive> findById(String id) {
        return jdbcTemplate.query(
                """
                        SELECT id, name, position, template_title, file_name, storage_type, storage_key, file_url, public_visible,
                               resume_json, created_at, updated_at
                        FROM resume_document
                        WHERE id = ?
                        """,
                rowMapper,
                id
        ).stream().findFirst();
    }

    public ResumeArchive save(ResumeArchive archive) {
        int updated = jdbcTemplate.update(
                """
                        UPDATE resume_document
                        SET name = ?, position = ?, template_title = ?, file_name = ?, storage_type = ?,
                            storage_key = ?, file_url = ?, public_visible = ?, resume_json = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                archive.name(),
                archive.position(),
                archive.templateTitle(),
                archive.fileName(),
                archive.storageType(),
                archive.storageKey(),
                archive.fileUrl(),
                Boolean.TRUE.equals(archive.publicVisible()),
                JsonSupport.write(archive.resume()),
                archive.id()
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                            INSERT INTO resume_document
                                (id, name, position, template_title, file_name, storage_type, storage_key, file_url, public_visible, resume_json)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    archive.id(),
                    archive.name(),
                    archive.position(),
                    archive.templateTitle(),
                    archive.fileName(),
                    archive.storageType(),
                    archive.storageKey(),
                    archive.fileUrl(),
                    Boolean.TRUE.equals(archive.publicVisible()),
                    JsonSupport.write(archive.resume())
            );
        }
        return findById(archive.id()).orElse(archive);
    }

    public void delete(String id) {
        jdbcTemplate.update("DELETE FROM resume_document WHERE id = ?", id);
    }

    private String format(Timestamp timestamp) {
        return timestamp == null ? "" : timestamp.toLocalDateTime().format(TIME_FORMATTER);
    }
}
