package top.codeflux.resumeMate.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.WorkItem;

import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class GeneratedResumeRepository {

    private static final String DEFAULT_ID = "default";
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };
    private static final TypeReference<List<ProjectItem>> PROJECT_LIST = new TypeReference<>() {
    };
    private static final TypeReference<List<WorkItem>> WORK_LIST = new TypeReference<>() {
    };
    private static final TypeReference<Education> EDUCATION_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<Education>> EDUCATION_LIST = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<ResumeDocumentData> rowMapper = (rs, rowNum) -> {
        Education education = JsonSupport.read(rs.getString("education_json"), EDUCATION_TYPE, new Education("", "", ""));
        List<Education> educations = JsonSupport.read(rs.getString("education_list_json"), EDUCATION_LIST, List.of());
        if (educations.isEmpty()) {
            educations = List.of(education);
        }
        return new ResumeDocumentData(
                rs.getString("name"),
                rs.getString("title"),
                JsonSupport.read(rs.getString("contacts_json"), STRING_LIST, List.of()),
                rs.getString("summary"),
                JsonSupport.read(rs.getString("skills_json"), STRING_LIST, List.of()),
                JsonSupport.read(rs.getString("projects_json"), PROJECT_LIST, List.of()),
                JsonSupport.read(rs.getString("work_json"), WORK_LIST, List.of()),
                education,
                educations,
                rs.getString("photo_url"),
                rs.getString("photo_storage_key")
        );
    };

    public GeneratedResumeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<ResumeDocumentData> findDefault() {
        String userId = CurrentUserContext.requiredUserId();
        return jdbcTemplate.query(
                """
                        SELECT name, title, contacts_json, summary, skills_json, projects_json, work_json,
                               education_json, education_list_json, photo_url, photo_storage_key
                        FROM generated_resume
                        WHERE user_id = ?
                        """,
                rowMapper,
                userId
        ).stream().findFirst();
    }

    public ResumeDocumentData saveDefault(ResumeDocumentData resume) {
        String userId = CurrentUserContext.requiredUserId();
        int updated = jdbcTemplate.update(
                """
                        UPDATE generated_resume
                        SET name = ?, title = ?, contacts_json = ?, summary = ?,
                            skills_json = ?, projects_json = ?,
                            work_json = ?, education_json = ?, education_list_json = ?, photo_url = ?, photo_storage_key = ?,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE user_id = ?
                        """,
                resume.name(),
                resume.title(),
                JsonSupport.write(resume.contacts()),
                resume.summary(),
                JsonSupport.write(resume.skills()),
                JsonSupport.write(resume.projects()),
                JsonSupport.write(resume.work()),
                JsonSupport.write(resume.education()),
                JsonSupport.write(resume.educations()),
                resume.photoUrl(),
                resume.photoStorageKey(),
                userId
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                            INSERT INTO generated_resume
                                (id, user_id, name, title, contacts_json, summary, skills_json, projects_json, work_json,
                                 education_json, education_list_json, photo_url, photo_storage_key)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    DEFAULT_ID + "-" + userId,
                    userId,
                    resume.name(),
                    resume.title(),
                    JsonSupport.write(resume.contacts()),
                    resume.summary(),
                    JsonSupport.write(resume.skills()),
                    JsonSupport.write(resume.projects()),
                    JsonSupport.write(resume.work()),
                    JsonSupport.write(resume.education()),
                    JsonSupport.write(resume.educations()),
                    resume.photoUrl(),
                    resume.photoStorageKey()
            );
        }
        return resume;
    }
}
