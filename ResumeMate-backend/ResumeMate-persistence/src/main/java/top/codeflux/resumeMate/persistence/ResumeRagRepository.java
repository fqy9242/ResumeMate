package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeKnowledgeChunk;

import java.util.List;

@Repository
public class ResumeRagRepository {

    public static final String SYSTEM_USER_ID = "system";
    public static final String SYSTEM_SCOPE = "system";
    public static final String USER_SCOPE = "user";

    private static final TypeReference<List<Double>> DOUBLE_LIST = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<ResumeKnowledgeChunk> rowMapper = (rs, rowNum) -> new ResumeKnowledgeChunk(
            rs.getString("id"),
            rs.getString("user_id"),
            rs.getString("scope"),
            rs.getString("source_type"),
            rs.getString("source_key"),
            rs.getString("title"),
            rs.getString("content"),
            JsonSupport.read(rs.getString("embedding_json"), DOUBLE_LIST, List.of()),
            rs.getString("metadata_json")
    );

    public ResumeRagRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void upsert(ResumeKnowledgeChunk chunk) {
        jdbcTemplate.update(
                """
                        INSERT INTO resume_rag_chunk (
                            id, user_id, scope, source_type, source_key, title, content, embedding_json, metadata_json
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE
                            user_id = VALUES(user_id),
                            scope = VALUES(scope),
                            source_type = VALUES(source_type),
                            source_key = VALUES(source_key),
                            title = VALUES(title),
                            content = VALUES(content),
                            embedding_json = VALUES(embedding_json),
                            metadata_json = VALUES(metadata_json),
                            updated_at = CURRENT_TIMESTAMP
                        """,
                chunk.id(),
                clean(chunk.userId(), SYSTEM_USER_ID),
                clean(chunk.scope(), SYSTEM_SCOPE),
                clean(chunk.sourceType(), ""),
                clean(chunk.sourceKey(), ""),
                clean(chunk.title(), ""),
                clean(chunk.content(), ""),
                JsonSupport.write(chunk.embedding() == null || chunk.embedding().isEmpty() ? null : chunk.embedding()),
                cleanJson(chunk.metadata())
        );
    }

    public void deleteSource(String userId, String sourceType, String sourceKey) {
        jdbcTemplate.update(
                "DELETE FROM resume_rag_chunk WHERE user_id = ? AND source_type = ? AND source_key = ?",
                clean(userId, SYSTEM_USER_ID),
                clean(sourceType, ""),
                clean(sourceKey, "")
        );
    }

    public List<ResumeKnowledgeChunk> findVisible(String userId, int limit) {
        String currentUserId = clean(userId, "");
        int safeLimit = Math.max(1, Math.min(limit, 500));
        if (currentUserId.isBlank()) {
            return jdbcTemplate.query(
                    """
                            SELECT id, user_id, scope, source_type, source_key, title, content, embedding_json, metadata_json
                            FROM resume_rag_chunk
                            WHERE scope = ?
                            ORDER BY updated_at DESC
                            LIMIT ?
                            """,
                    rowMapper,
                    SYSTEM_SCOPE,
                    safeLimit
            );
        }
        return jdbcTemplate.query(
                """
                        SELECT id, user_id, scope, source_type, source_key, title, content, embedding_json, metadata_json
                        FROM resume_rag_chunk
                        WHERE scope = ?
                           OR (scope = ? AND user_id = ?)
                        ORDER BY updated_at DESC
                        LIMIT ?
                        """,
                rowMapper,
                SYSTEM_SCOPE,
                USER_SCOPE,
                currentUserId,
                safeLimit
        );
    }

    public int countSystemChunks() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM resume_rag_chunk WHERE scope = ?",
                Integer.class,
                SYSTEM_SCOPE
        );
        return count == null ? 0 : count;
    }

    private String cleanJson(String value) {
        String text = clean(value, "{}");
        return text.isBlank() ? "{}" : text;
    }

    private String clean(String value, String fallback) {
        if (value == null || value.trim().isBlank()) {
            return fallback;
        }
        return value.trim();
    }
}
