package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.ResumeModels.HistoryRecord;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;

import java.util.List;

@Repository
@DependsOn("databaseSchemaInitializer")
public class HistoryRepository {

    private static final TypeReference<ResumeDocumentData> RESUME_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<HistoryRecord> rowMapper = (rs, rowNum) -> new HistoryRecord(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("version"),
            rs.getString("target"),
            rs.getInt("score"),
            rs.getString("status"),
            rs.getString("time_label"),
            rs.getString("icon"),
            rs.getString("tone"),
            JsonSupport.read(rs.getString("resume_json"), RESUME_TYPE, null)
    );

    public HistoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<HistoryRecord> findAll() {
        return jdbcTemplate.query(
                """
                        SELECT id, name, version, target, score, status, time_label, icon, tone, resume_json
                        FROM resume_history
                        ORDER BY updated_at DESC
                        """,
                rowMapper
        );
    }

    public HistoryRecord save(HistoryRecord record) {
        int updated = jdbcTemplate.update(
                """
                        UPDATE resume_history
                        SET name = ?, version = ?, target = ?, score = ?, status = ?, time_label = ?,
                            icon = ?, tone = ?, resume_json = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                record.name(),
                record.version(),
                record.target(),
                record.score(),
                record.status(),
                record.time(),
                record.icon(),
                record.tone(),
                JsonSupport.write(record.resume()),
                record.id()
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                            INSERT INTO resume_history
                                (id, name, version, target, score, status, time_label, icon, tone, resume_json)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    record.id(),
                    record.name(),
                    record.version(),
                    record.target(),
                    record.score(),
                    record.status(),
                    record.time(),
                    record.icon(),
                    record.tone(),
                    JsonSupport.write(record.resume())
            );
        }
        return record;
    }

    public void delete(String id) {
        jdbcTemplate.update("DELETE FROM resume_history WHERE id = ?", id);
    }

    public int count() {
        Integer value = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resume_history", Integer.class);
        return value == null ? 0 : value;
    }

    public int averageScore() {
        Integer value = jdbcTemplate.queryForObject("SELECT COALESCE(ROUND(AVG(score)), 0) FROM resume_history", Integer.class);
        return value == null ? 0 : value;
    }
}
