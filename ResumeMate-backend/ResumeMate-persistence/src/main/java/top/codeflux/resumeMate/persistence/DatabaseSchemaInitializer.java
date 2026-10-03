package top.codeflux.resumeMate.persistence;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;

@Component
public class DatabaseSchemaInitializer {

    private final MybatisPlusTemplate sql;

    public DatabaseSchemaInitializer(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    @PostConstruct
    public void initialize() {
        try {
            initializeSchema();
        } catch (RuntimeException error) {
            if (isDatabaseConnectionFailure(error)) {
                throw new IllegalStateException(
                        "数据库初始化失败：无法连接 MySQL。请先启动 MySQL 服务并确认 DB_URL/DB_USERNAME/DB_PASSWORD 配置正确；"
                                + "默认连接为 jdbc:mysql://localhost:3306/resumemate，默认账号为 root/123456。",
                        error
                );
            }
            throw error;
        }
    }

    private void initializeSchema() {
        sql.execute("""
                CREATE TABLE IF NOT EXISTS app_user (
                    id VARCHAR(64) PRIMARY KEY,
                    username VARCHAR(80) NOT NULL,
                    password_hash VARCHAR(220) NOT NULL,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    UNIQUE KEY uk_app_user_username (username)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS point_account (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    balance INT NOT NULL DEFAULT 0,
                    total_earned INT NOT NULL DEFAULT 0,
                    total_spent INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    UNIQUE KEY uk_point_account_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS point_task (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    task_code VARCHAR(80) NOT NULL,
                    title VARCHAR(120) NOT NULL DEFAULT '',
                    description VARCHAR(300) NOT NULL DEFAULT '',
                    reward_points INT NOT NULL DEFAULT 0,
                    status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',
                    completed_at TIMESTAMP NULL,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    UNIQUE KEY uk_point_task_user_code (user_id, task_code),
                    KEY idx_point_task_user_status (user_id, status)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS point_transaction (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    amount INT NOT NULL,
                    balance_after INT NOT NULL,
                    transaction_type VARCHAR(20) NOT NULL,
                    description VARCHAR(300) NOT NULL DEFAULT '',
                    source_code VARCHAR(80) NOT NULL DEFAULT '',
                    reference_id VARCHAR(120) NOT NULL DEFAULT '',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE KEY uk_point_transaction_reference (user_id, source_code, reference_id),
                    KEY idx_point_transaction_user_time (user_id, created_at)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS personal_profile (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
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
                    avatar_url MEDIUMTEXT,
                    avatar_storage_type VARCHAR(30) NOT NULL DEFAULT '',
                    avatar_storage_key VARCHAR(500) NOT NULL DEFAULT '',
                    avatar_content_type VARCHAR(80) NOT NULL DEFAULT '',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_personal_profile_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("personal_profile", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy'");
        addColumnIfMissing("personal_profile", "photo_url", "VARCHAR(1000) NOT NULL DEFAULT ''");
        sql.execute("ALTER TABLE personal_profile MODIFY COLUMN photo_url MEDIUMTEXT");
        addColumnIfMissing("personal_profile", "photo_storage_type", "VARCHAR(30) NOT NULL DEFAULT ''");
        addColumnIfMissing("personal_profile", "photo_storage_key", "VARCHAR(500) NOT NULL DEFAULT ''");
        addColumnIfMissing("personal_profile", "photo_content_type", "VARCHAR(80) NOT NULL DEFAULT ''");
        addColumnIfMissing("personal_profile", "avatar_url", "VARCHAR(1000) NOT NULL DEFAULT ''");
        sql.execute("ALTER TABLE personal_profile MODIFY COLUMN avatar_url MEDIUMTEXT");
        addColumnIfMissing("personal_profile", "avatar_storage_type", "VARCHAR(30) NOT NULL DEFAULT ''");
        addColumnIfMissing("personal_profile", "avatar_storage_key", "VARCHAR(500) NOT NULL DEFAULT ''");
        addColumnIfMissing("personal_profile", "avatar_content_type", "VARCHAR(80) NOT NULL DEFAULT ''");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS education_experience (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    school VARCHAR(120) NOT NULL DEFAULT '',
                    major VARCHAR(120) NOT NULL DEFAULT '',
                    degree VARCHAR(40) NOT NULL DEFAULT '',
                    start_date VARCHAR(40) NOT NULL DEFAULT '',
                    end_date VARCHAR(40) NOT NULL DEFAULT '',
                    description TEXT,
                    sort_order INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_education_experience_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("education_experience", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy'");
        addColumnIfMissing("education_experience", "sort_order", "INT NOT NULL DEFAULT 0");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS project_experience (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    name VARCHAR(160) NOT NULL DEFAULT '',
                    role VARCHAR(120) NOT NULL DEFAULT '',
                    period VARCHAR(80) NOT NULL DEFAULT '',
                    tags_json JSON,
                    description TEXT,
                    responsibilities_json JSON,
                    highlights_json JSON,
                    sort_order INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_project_experience_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("project_experience", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS skill_group (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    title VARCHAR(80) NOT NULL DEFAULT '',
                    icon VARCHAR(40) NOT NULL DEFAULT '',
                    sort_order INT NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_skill_group_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("skill_group", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy'");
        sql.execute("""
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
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_history (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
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
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_resume_history_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("resume_history", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS generated_resume (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    name VARCHAR(80) NOT NULL DEFAULT '',
                    title VARCHAR(120) NOT NULL DEFAULT '',
                    contacts_json JSON,
                    summary TEXT,
                    skills_json JSON,
                    projects_json JSON,
                    work_json JSON,
                    education_json JSON,
                    education_list_json JSON,
                    photo_url MEDIUMTEXT,
                    photo_storage_key VARCHAR(500) NOT NULL DEFAULT '',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_generated_resume_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("generated_resume", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy'");
        addColumnIfMissing("generated_resume", "photo_url", "VARCHAR(1000) NOT NULL DEFAULT ''");
        sql.execute("ALTER TABLE generated_resume MODIFY COLUMN photo_url MEDIUMTEXT");
        addColumnIfMissing("generated_resume", "photo_storage_key", "VARCHAR(500) NOT NULL DEFAULT ''");
        addColumnIfMissing("generated_resume", "education_list_json", "JSON");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_document (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    name VARCHAR(180) NOT NULL DEFAULT '',
                    position VARCHAR(160) NOT NULL DEFAULT '',
                    template_title VARCHAR(80) NOT NULL DEFAULT '',
                    file_name VARCHAR(220) NOT NULL DEFAULT '',
                    storage_type VARCHAR(30) NOT NULL DEFAULT '',
                    storage_key VARCHAR(500) NOT NULL DEFAULT '',
                    file_url VARCHAR(1000) NOT NULL DEFAULT '',
                    public_visible TINYINT(1) NOT NULL DEFAULT 0,
                    view_count INT NOT NULL DEFAULT 0,
                    source_type VARCHAR(30) NOT NULL DEFAULT 'generated',
                    content_type VARCHAR(120) NOT NULL DEFAULT 'application/pdf',
                    raw_text MEDIUMTEXT,
                    review_json JSON,
                    resume_json JSON,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_resume_document_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        addColumnIfMissing("resume_document", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy'");
        addColumnIfMissing("resume_document", "public_visible", "TINYINT(1) NOT NULL DEFAULT 0");
        addColumnIfMissing("resume_document", "view_count", "INT NOT NULL DEFAULT 0");
        addColumnIfMissing("resume_document", "source_type", "VARCHAR(30) NOT NULL DEFAULT 'generated'");
        addColumnIfMissing("resume_document", "content_type", "VARCHAR(120) NOT NULL DEFAULT 'application/pdf'");
        addColumnIfMissing("resume_document", "raw_text", "MEDIUMTEXT");
        addColumnIfMissing("resume_document", "review_json", "JSON");
        addIndexIfMissing(
                "resume_document",
                "idx_resume_document_user_created",
                "user_id, created_at"
        );
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_generation_task (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED',
                    stage VARCHAR(30) NOT NULL DEFAULT 'content',
                    progress INT NOT NULL DEFAULT 0,
                    message VARCHAR(500) NOT NULL DEFAULT '',
                    error_message TEXT,
                    resume_id VARCHAR(64) NOT NULL DEFAULT '',
                    template_title VARCHAR(80) NOT NULL DEFAULT '',
                    target_role VARCHAR(160) NOT NULL DEFAULT '',
                    answers_json JSON,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_resume_generation_task_user (user_id, created_at),
                    KEY idx_resume_generation_task_status (status, updated_at)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_rag_chunk (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL DEFAULT 'system',
                    scope VARCHAR(30) NOT NULL DEFAULT 'system',
                    source_type VARCHAR(40) NOT NULL DEFAULT '',
                    source_key VARCHAR(160) NOT NULL DEFAULT '',
                    title VARCHAR(180) NOT NULL DEFAULT '',
                    content MEDIUMTEXT,
                    embedding_json JSON,
                    metadata_json JSON,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_resume_rag_visible (scope, user_id),
                    KEY idx_resume_rag_source (user_id, source_type, source_key)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS community_resume_reaction (
                    resume_id VARCHAR(64) NOT NULL,
                    user_id VARCHAR(64) NOT NULL,
                    reaction_type VARCHAR(20) NOT NULL,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (resume_id, user_id, reaction_type),
                    KEY idx_community_reaction_resume (resume_id),
                    KEY idx_community_reaction_user (user_id, reaction_type)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS community_resume_comment (
                    id VARCHAR(64) PRIMARY KEY,
                    resume_id VARCHAR(64) NOT NULL,
                    user_id VARCHAR(64) NOT NULL,
                    content TEXT,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    KEY idx_community_comment_resume (resume_id, created_at),
                    KEY idx_community_comment_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS app_notification (
                    id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) NOT NULL,
                    actor_user_id VARCHAR(64) NOT NULL DEFAULT '',
                    actor_name VARCHAR(80) NOT NULL DEFAULT '',
                    resume_id VARCHAR(64) NOT NULL DEFAULT '',
                    resume_name VARCHAR(180) NOT NULL DEFAULT '',
                    notification_type VARCHAR(30) NOT NULL DEFAULT '',
                    title VARCHAR(160) NOT NULL DEFAULT '',
                    content VARCHAR(500) NOT NULL DEFAULT '',
                    read_flag TINYINT(1) NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    KEY idx_app_notification_user (user_id, read_flag, created_at),
                    KEY idx_app_notification_resume (resume_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_contact_access (
                    id VARCHAR(64) PRIMARY KEY,
                    resume_id VARCHAR(64) NOT NULL,
                    owner_user_id VARCHAR(64) NOT NULL,
                    viewer_user_id VARCHAR(64) NOT NULL,
                    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                    requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    approved_at TIMESTAMP NULL,
                    UNIQUE KEY uk_resume_contact_viewer (resume_id, viewer_user_id),
                    KEY idx_resume_contact_owner (owner_user_id, status),
                    KEY idx_resume_contact_viewer (viewer_user_id, resume_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
        migrateLegacyRowsToOnlyUser();
    }

    private void addColumnIfMissing(String tableName, String columnName, String definition) {
        Integer count = sql.queryForObject(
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
            sql.execute("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + definition);
        }
    }

    private void addIndexIfMissing(String tableName, String indexName, String columns) {
        Integer count = sql.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.statistics
                        WHERE table_schema = DATABASE()
                          AND table_name = ?
                          AND index_name = ?
                        """,
                Integer.class,
                tableName,
                indexName
        );
        if (count == null || count == 0) {
            sql.execute("ALTER TABLE " + tableName + " ADD INDEX " + indexName + " (" + columns + ")");
        }
    }

    private void migrateLegacyRowsToOnlyUser() {
        Integer userCount = sql.queryForObject("SELECT COUNT(*) FROM app_user", Integer.class);
        if (userCount == null || userCount != 1) {
            return;
        }
        String userId = sql.queryForObject("SELECT id FROM app_user LIMIT 1", String.class);
        if (userId == null || userId.isBlank()) {
            return;
        }
        for (String tableName : new String[]{
                "personal_profile",
                "education_experience",
                "project_experience",
                "skill_group",
                "resume_history",
                "generated_resume",
                "resume_document"
        }) {
            sql.update("UPDATE " + tableName + " SET user_id = ? WHERE user_id = 'legacy'", userId);
        }
    }

    private boolean isDatabaseConnectionFailure(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String className = current.getClass().getName();
            if (className.contains("CannotGetJdbcConnectionException")
                    || className.contains("CommunicationsException")
                    || className.contains("CJCommunicationsException")
                    || current instanceof java.net.ConnectException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
