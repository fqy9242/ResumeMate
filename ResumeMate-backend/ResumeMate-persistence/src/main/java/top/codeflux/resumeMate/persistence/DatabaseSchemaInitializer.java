package top.codeflux.resumeMate.persistence;

import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DatabaseSchemaInitializer {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseSchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void initialize() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS personal_profile (
                    id VARCHAR(64) PRIMARY KEY,
                    name VARCHAR(80) NOT NULL DEFAULT '',
                    gender VARCHAR(20) NOT NULL DEFAULT '',
                    birth_date VARCHAR(40) NOT NULL DEFAULT '',
                    phone VARCHAR(40) NOT NULL DEFAULT '',
                    email VARCHAR(120) NOT NULL DEFAULT '',
                    education VARCHAR(40) NOT NULL DEFAULT '',
                    target_role VARCHAR(120) NOT NULL DEFAULT '',
                    introduction TEXT,
                    photo_url MEDIUMTEXT,
                    photo_storage_type VARCHAR(30) NOT NULL DEFAULT '',
                    photo_storage_key VARCHAR(500) NOT NULL DEFAULT '',
                    photo_content_type VARCHAR(80) NOT NULL DEFAULT '',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("personal_profile", "photo_url", "VARCHAR(1000) NOT NULL DEFAULT ''");
        jdbcTemplate.execute("ALTER TABLE personal_profile MODIFY COLUMN photo_url MEDIUMTEXT");
        addColumnIfMissing("personal_profile", "photo_storage_type", "VARCHAR(30) NOT NULL DEFAULT ''");
        addColumnIfMissing("personal_profile", "photo_storage_key", "VARCHAR(500) NOT NULL DEFAULT ''");
        addColumnIfMissing("personal_profile", "photo_content_type", "VARCHAR(80) NOT NULL DEFAULT ''");
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS education_experience (
                    id VARCHAR(64) PRIMARY KEY,
                    school VARCHAR(120) NOT NULL DEFAULT '',
                    major VARCHAR(120) NOT NULL DEFAULT '',
                    degree VARCHAR(40) NOT NULL DEFAULT '',
                    start_date VARCHAR(40) NOT NULL DEFAULT '',
                    end_date VARCHAR(40) NOT NULL DEFAULT '',
                    description TEXT,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS project_experience (
                    id VARCHAR(64) PRIMARY KEY,
                    name VARCHAR(160) NOT NULL DEFAULT '',
                    role VARCHAR(120) NOT NULL DEFAULT '',
                    period VARCHAR(80) NOT NULL DEFAULT '',
                    tags_json JSON,
                    description TEXT,
                    responsibilities_json JSON,
                    highlights_json JSON,
                    sort_order INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS skill_group (
                    id VARCHAR(64) PRIMARY KEY,
                    title VARCHAR(80) NOT NULL DEFAULT '',
                    icon VARCHAR(40) NOT NULL DEFAULT '',
                    sort_order INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS skill_item (
                    id VARCHAR(64) PRIMARY KEY,
                    group_id VARCHAR(64) NOT NULL,
                    name VARCHAR(120) NOT NULL DEFAULT '',
                    level VARCHAR(40) NOT NULL DEFAULT '',
                    percent INT NOT NULL DEFAULT 0,
                    sort_order INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    CONSTRAINT fk_skill_item_group FOREIGN KEY (group_id) REFERENCES skill_group (id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS resume_history (
                    id VARCHAR(64) PRIMARY KEY,
                    name VARCHAR(180) NOT NULL DEFAULT '',
                    version VARCHAR(80) NOT NULL DEFAULT '',
                    target VARCHAR(160) NOT NULL DEFAULT '',
                    score INT NOT NULL DEFAULT 0,
                    status VARCHAR(40) NOT NULL DEFAULT '',
                    time_label VARCHAR(40) NOT NULL DEFAULT '',
                    icon VARCHAR(40) NOT NULL DEFAULT '',
                    tone VARCHAR(40) NOT NULL DEFAULT '',
                    resume_json JSON,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS generated_resume (
                    id VARCHAR(64) PRIMARY KEY,
                    name VARCHAR(80) NOT NULL DEFAULT '',
                    title VARCHAR(120) NOT NULL DEFAULT '',
                    contacts_json JSON,
                    summary TEXT,
                    skills_json JSON,
                    projects_json JSON,
                    work_json JSON,
                    education_json JSON,
                    photo_url MEDIUMTEXT,
                    photo_storage_key VARCHAR(500) NOT NULL DEFAULT '',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("generated_resume", "photo_url", "VARCHAR(1000) NOT NULL DEFAULT ''");
        jdbcTemplate.execute("ALTER TABLE generated_resume MODIFY COLUMN photo_url MEDIUMTEXT");
        addColumnIfMissing("generated_resume", "photo_storage_key", "VARCHAR(500) NOT NULL DEFAULT ''");
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS resume_document (
                    id VARCHAR(64) PRIMARY KEY,
                    name VARCHAR(180) NOT NULL DEFAULT '',
                    position VARCHAR(160) NOT NULL DEFAULT '',
                    template_title VARCHAR(80) NOT NULL DEFAULT '',
                    file_name VARCHAR(220) NOT NULL DEFAULT '',
                    storage_type VARCHAR(30) NOT NULL DEFAULT '',
                    storage_key VARCHAR(500) NOT NULL DEFAULT '',
                    file_url VARCHAR(1000) NOT NULL DEFAULT '',
                    public_visible TINYINT(1) NOT NULL DEFAULT 0,
                    resume_json JSON,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("resume_document", "public_visible", "TINYINT(1) NOT NULL DEFAULT 0");
    }

    private void addColumnIfMissing(String tableName, String columnName, String definition) {
        Integer count = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.columns
                        WHERE table_schema = DATABASE()
                          AND table_name = ?
                          AND column_name = ?
                        """,
                Integer.class,
                tableName,
                columnName
        );
        if (count == null || count == 0) {
            jdbcTemplate.execute("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + definition);
        }
    }
}
