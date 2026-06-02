package top.codeflux.resumeMate.persistence;

import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.domain.ResumeModels.SkillGroup;
import top.codeflux.resumeMate.domain.ResumeModels.SkillItem;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@DependsOn("databaseSchemaInitializer")
public class SkillRepository {

    private final JdbcTemplate jdbcTemplate;

    public SkillRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SkillGroup> findGroups() {
        String userId = CurrentUserContext.requiredUserId();
        return jdbcTemplate.query(
                """
                        SELECT id, title, icon
                        FROM skill_group
                        WHERE user_id = ?
                        ORDER BY sort_order ASC, updated_at DESC
                        """,
                (groupRs, rowNum) -> {
                    String groupId = groupRs.getString("id");
                    List<SkillItem> skills = jdbcTemplate.query(
                            """
                                    SELECT name, level, percent
                                    FROM skill_item
                                    WHERE group_id = ?
                                    ORDER BY sort_order ASC, updated_at DESC
                                    """,
                            (skillRs, skillRowNum) -> new SkillItem(
                                    skillRs.getString("name"),
                                    skillRs.getString("level"),
                                    skillRs.getInt("percent")
                            ),
                            groupId
                    );
                    return new SkillGroup(
                            groupRs.getString("title"),
                            groupRs.getString("icon"),
                            skills.size() + " 项技能",
                            List.copyOf(skills)
                    );
                }
                ,
                userId
        );
    }

    public List<SkillGroup> saveSkill(String category, String icon, SkillItem skill) {
        String groupId = findGroupIdByTitle(category).orElseGet(() -> createGroup(category, icon));
        String existingItemId = findSkillItemId(groupId, skill.name()).orElse(null);
        if (existingItemId == null) {
            Integer nextOrder = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM skill_item WHERE group_id = ?",
                    Integer.class,
                    groupId
            );
            jdbcTemplate.update(
                    """
                            INSERT INTO skill_item (id, group_id, name, level, percent, sort_order)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """,
                    "skill-" + UUID.randomUUID(),
                    groupId,
                    skill.name(),
                    skill.level(),
                    skill.percent(),
                    nextOrder == null ? 0 : nextOrder
            );
        } else {
            jdbcTemplate.update(
                    """
                            UPDATE skill_item
                            SET level = ?, percent = ?, updated_at = CURRENT_TIMESTAMP
                            WHERE id = ?
                            """,
                    skill.level(),
                    skill.percent(),
                    existingItemId
            );
        }
        return findGroups();
    }

    public int countSkills() {
        Integer value = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM skill_item item
                        INNER JOIN skill_group grp ON grp.id = item.group_id
                        WHERE grp.user_id = ?
                        """,
                Integer.class,
                CurrentUserContext.requiredUserId()
        );
        return value == null ? 0 : value;
    }

    private Optional<String> findGroupIdByTitle(String title) {
        String userId = CurrentUserContext.requiredUserId();
        List<String> ids = jdbcTemplate.query(
                "SELECT id FROM skill_group WHERE title = ? AND user_id = ?",
                (rs, rowNum) -> rs.getString("id"),
                title,
                userId
        );
        return ids.stream().findFirst();
    }

    private Optional<String> findSkillItemId(String groupId, String name) {
        List<String> ids = jdbcTemplate.query(
                "SELECT id FROM skill_item WHERE group_id = ? AND name = ?",
                (rs, rowNum) -> rs.getString("id"),
                groupId,
                name
        );
        return ids.stream().findFirst();
    }

    private String createGroup(String title, String icon) {
        String userId = CurrentUserContext.requiredUserId();
        String groupId = "skill-group-" + UUID.randomUUID();
        Integer nextOrder = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM skill_group WHERE user_id = ?",
                Integer.class,
                userId
        );
        jdbcTemplate.update(
                """
                        INSERT INTO skill_group (id, user_id, title, icon, sort_order)
                        VALUES (?, ?, ?, ?, ?)
                        """,
                groupId,
                userId,
                title,
                icon,
                nextOrder == null ? 0 : nextOrder
        );
        return groupId;
    }
}
