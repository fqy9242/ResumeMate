package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectExperience;

import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ProjectRepository {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<ProjectExperience> rowMapper = (rs, rowNum) -> new ProjectExperience(
            rs.getString("id"),
            rs.getString("name"),
            rs.getString("role"),
            rs.getString("period"),
            JsonSupport.read(rs.getString("tags_json"), STRING_LIST, List.of()),
            rs.getString("description"),
            JsonSupport.read(rs.getString("responsibilities_json"), STRING_LIST, List.of()),
            JsonSupport.read(rs.getString("highlights_json"), STRING_LIST, List.of())
    );

    public ProjectRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ProjectExperience> findAll() {
        return jdbcTemplate.query(
                """
                        SELECT id, name, role, period, tags_json, description, responsibilities_json, highlights_json
                        FROM project_experience
                        ORDER BY sort_order ASC, updated_at DESC
                        """,
                rowMapper
        );
    }

    public Optional<ProjectExperience> findById(String id) {
        return jdbcTemplate.query(
                """
                        SELECT id, name, role, period, tags_json, description, responsibilities_json, highlights_json
                        FROM project_experience
                        WHERE id = ?
                        """,
                rowMapper,
                id
        ).stream().findFirst();
    }

    public ProjectExperience save(ProjectExperience project) {
        int updated = jdbcTemplate.update(
                """
                        UPDATE project_experience
                        SET name = ?, role = ?, period = ?, tags_json = ?, description = ?,
                            responsibilities_json = ?, highlights_json = ?,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                project.name(),
                project.role(),
                project.period(),
                JsonSupport.write(project.tags()),
                project.description(),
                JsonSupport.write(project.responsibilities()),
                JsonSupport.write(project.highlights()),
                project.id()
        );
        if (updated == 0) {
            Integer nextOrder = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM project_experience",
                    Integer.class
            );
            jdbcTemplate.update(
                    """
                            INSERT INTO project_experience
                                (id, name, role, period, tags_json, description, responsibilities_json, highlights_json, sort_order)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    project.id(),
                    project.name(),
                    project.role(),
                    project.period(),
                    JsonSupport.write(project.tags()),
                    project.description(),
                    JsonSupport.write(project.responsibilities()),
                    JsonSupport.write(project.highlights()),
                    nextOrder == null ? 0 : nextOrder
            );
        }
        return project;
    }

    public void delete(String id) {
        jdbcTemplate.update("DELETE FROM project_experience WHERE id = ?", id);
    }

    public int count() {
        Integer value = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM project_experience", Integer.class);
        return value == null ? 0 : value;
    }
}
