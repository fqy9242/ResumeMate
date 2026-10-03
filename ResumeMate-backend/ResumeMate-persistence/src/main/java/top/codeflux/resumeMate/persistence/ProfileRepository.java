package top.codeflux.resumeMate.persistence;

import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.RowMapper;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.domain.ResumeModels.EducationExperience;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;

import java.util.List;
import java.util.Optional;

@Repository
@DependsOn("databaseSchemaInitializer")
public class ProfileRepository {

    private static final String DEFAULT_PROFILE_ID = "default";

    private final MybatisPlusTemplate sql;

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
            rs.getString("photo_content_type"),
            rs.getString("avatar_url"),
            rs.getString("avatar_storage_type"),
            rs.getString("avatar_storage_key"),
            rs.getString("avatar_content_type")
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

    public ProfileRepository(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    public Optional<PersonalProfile> findDefault() {
        String userId = CurrentUserContext.requiredUserId();
        List<PersonalProfile> profiles = sql.query(
                """
                        SELECT name, gender, birth_date, phone, email, education, target_role, introduction,
                               photo_url, photo_storage_type, photo_storage_key, photo_content_type,
                               avatar_url, avatar_storage_type, avatar_storage_key, avatar_content_type
                        FROM personal_profile
                        WHERE user_id = ?
                        """,
                rowMapper,
                userId
        );
        return profiles.stream().findFirst();
    }

    public Optional<StoredAvatar> findAvatarByUserId(String userId) {
        String resolvedUserId = userId == null ? "" : userId.trim();
        if (resolvedUserId.isBlank()) {
            return Optional.empty();
        }
        return sql.query(
                """
                        SELECT pp.avatar_url, pp.avatar_storage_type, pp.avatar_storage_key, pp.avatar_content_type
                        FROM personal_profile pp
                        WHERE pp.user_id = ?
                          AND EXISTS (
                              SELECT 1
                              FROM resume_document rd
                              WHERE rd.user_id = pp.user_id
                                AND rd.public_visible = 1
                          )
                        """,
                (rs, rowNum) -> new StoredAvatar(
                        rs.getString("avatar_url"),
                        rs.getString("avatar_storage_type"),
                        rs.getString("avatar_storage_key"),
                        rs.getString("avatar_content_type")
                ),
                resolvedUserId
        ).stream().findFirst();
    }

    public PersonalProfile saveDefault(PersonalProfile profile) {
        String userId = CurrentUserContext.requiredUserId();
        int updated = sql.update(
                """
                        UPDATE personal_profile
                        SET name = ?, gender = ?, birth_date = ?, phone = ?, email = ?, education = ?,
                             target_role = ?, introduction = ?, photo_url = ?, photo_storage_type = ?,
                             photo_storage_key = ?, photo_content_type = ?, avatar_url = ?, avatar_storage_type = ?,
                             avatar_storage_key = ?, avatar_content_type = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE user_id = ?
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
                profile.avatarUrl(),
                profile.avatarStorageType(),
                profile.avatarStorageKey(),
                profile.avatarContentType(),
                userId
        );
        if (updated == 0) {
            sql.update(
                    """
                            INSERT INTO personal_profile
                                (id, user_id, name, gender, birth_date, phone, email, education, target_role, introduction,
                                 photo_url, photo_storage_type, photo_storage_key, photo_content_type,
                                 avatar_url, avatar_storage_type, avatar_storage_key, avatar_content_type)
                             VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                             """,
                    DEFAULT_PROFILE_ID + "-" + userId,
                    userId,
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
                    profile.avatarUrl(),
                    profile.avatarStorageType(),
                    profile.avatarStorageKey(),
                    profile.avatarContentType()
            );
        }
        return profile;
    }

    public List<EducationExperience> findEducationExperiences() {
        String userId = CurrentUserContext.requiredUserId();
        return sql.query(
                """
                        SELECT id, school, major, degree, start_date, end_date, description
                        FROM education_experience
                        WHERE user_id = ?
                        ORDER BY sort_order ASC, created_at ASC, id ASC
                        """,
                educationRowMapper,
                userId
        );
    }

    public List<EducationExperience> saveEducationExperiences(List<EducationExperience> educations) {
        String userId = CurrentUserContext.requiredUserId();
        sql.update("DELETE FROM education_experience WHERE user_id = ?", userId);
        for (int index = 0; index < educations.size(); index++) {
            EducationExperience education = educations.get(index);
            sql.update(
                    """
                            INSERT INTO education_experience
                                (id, user_id, school, major, degree, start_date, end_date, description, sort_order)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    education.id(),
                    userId,
                    education.school(),
                    education.major(),
                    education.degree(),
                    education.startDate(),
                    education.endDate(),
                    education.description(),
                    index
            );
        }
        return findEducationExperiences();
    }

    public record StoredAvatar(
            String url,
            String storageType,
            String storageKey,
            String contentType
    ) {
    }
}
