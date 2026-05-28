package top.codeflux.resumeMate.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.ResumeModels.EducationExperience;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;

import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ProfileRepository {

    private static final String DEFAULT_PROFILE_ID = "default";

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<PersonalProfile> rowMapper = (rs, rowNum) -> new PersonalProfile(
            rs.getString("name"),
            rs.getString("gender"),
            rs.getString("birth_date"),
            rs.getString("phone"),
            rs.getString("email"),
            rs.getString("education"),
            rs.getString("target_role"),
            rs.getString("introduction"),
            rs.getString("photo_url"),
            rs.getString("photo_storage_type"),
            rs.getString("photo_storage_key"),
            rs.getString("photo_content_type")
    );

    private final RowMapper<EducationExperience> educationRowMapper = (rs, rowNum) -> new EducationExperience(
            rs.getString("id"),
            rs.getString("school"),
            rs.getString("major"),
            rs.getString("degree"),
            rs.getString("start_date"),
            rs.getString("end_date"),
            rs.getString("description")
    );

    public ProfileRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<PersonalProfile> findDefault() {
        List<PersonalProfile> profiles = jdbcTemplate.query(
                """
                        SELECT name, gender, birth_date, phone, email, education, target_role, introduction,
                               photo_url, photo_storage_type, photo_storage_key, photo_content_type
                        FROM personal_profile
                        WHERE id = ?
                        """,
                rowMapper,
                DEFAULT_PROFILE_ID
        );
        return profiles.stream().findFirst();
    }

    public PersonalProfile saveDefault(PersonalProfile profile) {
        int updated = jdbcTemplate.update(
                """
                        UPDATE personal_profile
                        SET name = ?, gender = ?, birth_date = ?, phone = ?, email = ?, education = ?,
                            target_role = ?, introduction = ?, photo_url = ?, photo_storage_type = ?,
                            photo_storage_key = ?, photo_content_type = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                profile.name(),
                profile.gender(),
                profile.birthDate(),
                profile.phone(),
                profile.email(),
                profile.education(),
                profile.targetRole(),
                profile.introduction(),
                profile.photoUrl(),
                profile.photoStorageType(),
                profile.photoStorageKey(),
                profile.photoContentType(),
                DEFAULT_PROFILE_ID
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                            INSERT INTO personal_profile
                                (id, name, gender, birth_date, phone, email, education, target_role, introduction,
                                 photo_url, photo_storage_type, photo_storage_key, photo_content_type)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    DEFAULT_PROFILE_ID,
                    profile.name(),
                    profile.gender(),
                    profile.birthDate(),
                    profile.phone(),
                    profile.email(),
                    profile.education(),
                    profile.targetRole(),
                    profile.introduction(),
                    profile.photoUrl(),
                    profile.photoStorageType(),
                    profile.photoStorageKey(),
                    profile.photoContentType()
            );
        }
        return profile;
    }

    public Optional<EducationExperience> findDefaultEducation() {
        List<EducationExperience> values = jdbcTemplate.query(
                "SELECT id, school, major, degree, start_date, end_date, description FROM education_experience WHERE id = ?",
                educationRowMapper,
                DEFAULT_PROFILE_ID
        );
        return values.stream().findFirst();
    }

    public EducationExperience saveDefaultEducation(EducationExperience education) {
        int updated = jdbcTemplate.update(
                """
                        UPDATE education_experience
                        SET school = ?, major = ?, degree = ?, start_date = ?, end_date = ?, description = ?,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                education.school(),
                education.major(),
                education.degree(),
                education.startDate(),
                education.endDate(),
                education.description(),
                DEFAULT_PROFILE_ID
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                            INSERT INTO education_experience
                                (id, school, major, degree, start_date, end_date, description)
                            VALUES (?, ?, ?, ?, ?, ?, ?)
                            """,
                    DEFAULT_PROFILE_ID,
                    education.school(),
                    education.major(),
                    education.degree(),
                    education.startDate(),
                    education.endDate(),
                    education.description()
            );
        }
        return education;
    }
}
