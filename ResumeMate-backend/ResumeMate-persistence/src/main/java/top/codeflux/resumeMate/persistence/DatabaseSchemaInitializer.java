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
                    id VARCHAR(64) PRIMARY KEY COMMENT '用户主键ID',
                    username VARCHAR(80) NOT NULL COMMENT '登录用户名',
                    password_hash VARCHAR(220) NOT NULL COMMENT '登录密码哈希',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_app_user_username (username)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户账号表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS point_account (
                    id VARCHAR(64) PRIMARY KEY COMMENT '积分账户主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    balance INT NOT NULL DEFAULT 0 COMMENT '当前可用积分',
                    total_earned INT NOT NULL DEFAULT 0 COMMENT '累计获得积分',
                    total_spent INT NOT NULL DEFAULT 0 COMMENT '累计消耗积分',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_point_account_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户积分账户表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS point_task (
                    id VARCHAR(64) PRIMARY KEY COMMENT '积分任务记录主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    task_code VARCHAR(80) NOT NULL COMMENT '任务业务编码',
                    title VARCHAR(120) NOT NULL DEFAULT '' COMMENT '任务标题',
                    description VARCHAR(300) NOT NULL DEFAULT '' COMMENT '任务说明',
                    reward_points INT NOT NULL DEFAULT 0 COMMENT '任务奖励积分',
                    status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED' COMMENT '任务状态',
                    completed_at TIMESTAMP NULL COMMENT '任务完成时间',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_point_task_user_code (user_id, task_code),
                    KEY idx_point_task_user_status (user_id, status)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户积分任务记录表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS point_transaction (
                    id VARCHAR(64) PRIMARY KEY COMMENT '积分流水主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    amount INT NOT NULL COMMENT '积分变动数量',
                    balance_after INT NOT NULL COMMENT '变动后积分余额',
                    transaction_type VARCHAR(20) NOT NULL COMMENT '积分变动类型',
                    description VARCHAR(300) NOT NULL DEFAULT '' COMMENT '积分变动说明',
                    source_code VARCHAR(80) NOT NULL DEFAULT '' COMMENT '积分来源业务编码',
                    reference_id VARCHAR(120) NOT NULL DEFAULT '' COMMENT '关联业务记录ID',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    UNIQUE KEY uk_point_transaction_reference (user_id, source_code, reference_id),
                    KEY idx_point_transaction_user_time (user_id, created_at)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户积分收支流水表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS personal_profile (
                    id VARCHAR(64) PRIMARY KEY COMMENT '个人资料主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    name VARCHAR(80) NOT NULL DEFAULT '' COMMENT '真实姓名',
                    gender VARCHAR(20) NOT NULL DEFAULT '' COMMENT '性别',
                    birth_date VARCHAR(40) NOT NULL DEFAULT '' COMMENT '出生日期',
                    phone VARCHAR(40) NOT NULL DEFAULT '' COMMENT '手机号码',
                    email VARCHAR(120) NOT NULL DEFAULT '' COMMENT '电子邮箱',
                    education VARCHAR(40) NOT NULL DEFAULT '' COMMENT '最高学历',
                    target_role VARCHAR(120) NOT NULL DEFAULT '' COMMENT '默认目标岗位',
                    introduction TEXT COMMENT '个人介绍',
                    photo_url MEDIUMTEXT COMMENT '简历证件照访问地址',
                    photo_storage_type VARCHAR(30) NOT NULL DEFAULT '' COMMENT '简历证件照存储类型',
                    photo_storage_key VARCHAR(500) NOT NULL DEFAULT '' COMMENT '简历证件照存储键',
                    photo_content_type VARCHAR(80) NOT NULL DEFAULT '' COMMENT '简历证件照媒体类型',
                    avatar_url MEDIUMTEXT COMMENT '用户头像访问地址',
                    avatar_storage_type VARCHAR(30) NOT NULL DEFAULT '' COMMENT '用户头像存储类型',
                    avatar_storage_key VARCHAR(500) NOT NULL DEFAULT '' COMMENT '用户头像存储键',
                    avatar_content_type VARCHAR(80) NOT NULL DEFAULT '' COMMENT '用户头像媒体类型',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_personal_profile_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户个人资料表'
                """);
        addColumnIfMissing("personal_profile", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy' COMMENT '所属用户ID'");
        addColumnIfMissing("personal_profile", "photo_url", "VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '简历证件照访问地址'");
        sql.execute("ALTER TABLE personal_profile MODIFY COLUMN photo_url MEDIUMTEXT COMMENT '简历证件照访问地址'");
        addColumnIfMissing("personal_profile", "photo_storage_type", "VARCHAR(30) NOT NULL DEFAULT '' COMMENT '简历证件照存储类型'");
        addColumnIfMissing("personal_profile", "photo_storage_key", "VARCHAR(500) NOT NULL DEFAULT '' COMMENT '简历证件照存储键'");
        addColumnIfMissing("personal_profile", "photo_content_type", "VARCHAR(80) NOT NULL DEFAULT '' COMMENT '简历证件照媒体类型'");
        addColumnIfMissing("personal_profile", "avatar_url", "VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '用户头像访问地址'");
        sql.execute("ALTER TABLE personal_profile MODIFY COLUMN avatar_url MEDIUMTEXT COMMENT '用户头像访问地址'");
        addColumnIfMissing("personal_profile", "avatar_storage_type", "VARCHAR(30) NOT NULL DEFAULT '' COMMENT '用户头像存储类型'");
        addColumnIfMissing("personal_profile", "avatar_storage_key", "VARCHAR(500) NOT NULL DEFAULT '' COMMENT '用户头像存储键'");
        addColumnIfMissing("personal_profile", "avatar_content_type", "VARCHAR(80) NOT NULL DEFAULT '' COMMENT '用户头像媒体类型'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS education_experience (
                    id VARCHAR(64) PRIMARY KEY COMMENT '教育经历主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    school VARCHAR(120) NOT NULL DEFAULT '' COMMENT '学校名称',
                    major VARCHAR(120) NOT NULL DEFAULT '' COMMENT '专业名称',
                    degree VARCHAR(40) NOT NULL DEFAULT '' COMMENT '学历或学位',
                    start_date VARCHAR(40) NOT NULL DEFAULT '' COMMENT '入学时间',
                    end_date VARCHAR(40) NOT NULL DEFAULT '' COMMENT '毕业时间',
                    description TEXT COMMENT '教育经历说明',
                    sort_order INT NOT NULL DEFAULT 0 COMMENT '展示排序值',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_education_experience_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户教育经历表'
                """);
        addColumnIfMissing("education_experience", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy' COMMENT '所属用户ID'");
        addColumnIfMissing("education_experience", "sort_order", "INT NOT NULL DEFAULT 0 COMMENT '展示排序值'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS project_experience (
                    id VARCHAR(64) PRIMARY KEY COMMENT '项目经历主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    name VARCHAR(160) NOT NULL DEFAULT '' COMMENT '项目名称',
                    role VARCHAR(120) NOT NULL DEFAULT '' COMMENT '项目角色',
                    period VARCHAR(80) NOT NULL DEFAULT '' COMMENT '项目起止时间',
                    tags_json JSON COMMENT '项目技术标签JSON',
                    description TEXT COMMENT '项目简介',
                    responsibilities_json JSON COMMENT '项目职责列表JSON',
                    highlights_json JSON COMMENT '项目亮点列表JSON',
                    sort_order INT NOT NULL DEFAULT 0 COMMENT '展示排序值',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_project_experience_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户项目经历表'
                """);
        addColumnIfMissing("project_experience", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy' COMMENT '所属用户ID'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS skill_group (
                    id VARCHAR(64) PRIMARY KEY COMMENT '技能分类主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    title VARCHAR(80) NOT NULL DEFAULT '' COMMENT '技能分类名称',
                    icon VARCHAR(40) NOT NULL DEFAULT '' COMMENT '技能分类图标标识',
                    sort_order INT NOT NULL DEFAULT 0 COMMENT '展示排序值',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_skill_group_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户技能分类表'
                """);
        addColumnIfMissing("skill_group", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy' COMMENT '所属用户ID'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS skill_item (
                    id VARCHAR(64) PRIMARY KEY COMMENT '技能明细主键ID',
                    group_id VARCHAR(64) NOT NULL COMMENT '所属技能分类ID',
                    name VARCHAR(120) NOT NULL DEFAULT '' COMMENT '技能名称',
                    level VARCHAR(40) NOT NULL DEFAULT '' COMMENT '技能熟练程度',
                    percent INT NOT NULL DEFAULT 0 COMMENT '技能掌握百分比',
                    sort_order INT NOT NULL DEFAULT 0 COMMENT '展示排序值',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_skill_item_group (group_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户技能明细表'
                """);
        dropForeignKeyIfExists("skill_item", "fk_skill_item_group");
        renameIndexIfNeeded("skill_item", "fk_skill_item_group", "idx_skill_item_group");
        addSingleColumnIndexIfMissing("skill_item", "idx_skill_item_group", "group_id");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_history (
                    id VARCHAR(64) PRIMARY KEY COMMENT '简历历史主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    name VARCHAR(180) NOT NULL DEFAULT '' COMMENT '简历名称',
                    version VARCHAR(80) NOT NULL DEFAULT '' COMMENT '简历版本名称',
                    target VARCHAR(160) NOT NULL DEFAULT '' COMMENT '目标岗位',
                    score INT NOT NULL DEFAULT 0 COMMENT '简历评分',
                    status VARCHAR(40) NOT NULL DEFAULT '' COMMENT '历史记录状态',
                    time_label VARCHAR(40) NOT NULL DEFAULT '' COMMENT '前端展示时间文本',
                    icon VARCHAR(40) NOT NULL DEFAULT '' COMMENT '前端图标标识',
                    tone VARCHAR(40) NOT NULL DEFAULT '' COMMENT '前端主题色标识',
                    resume_json JSON COMMENT '简历结构化内容JSON',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_resume_history_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='简历历史版本表'
                """);
        addColumnIfMissing("resume_history", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy' COMMENT '所属用户ID'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS generated_resume (
                    id VARCHAR(64) PRIMARY KEY COMMENT '生成简历主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    name VARCHAR(80) NOT NULL DEFAULT '' COMMENT '求职者姓名',
                    title VARCHAR(120) NOT NULL DEFAULT '' COMMENT '简历目标岗位标题',
                    contacts_json JSON COMMENT '联系方式列表JSON',
                    summary TEXT COMMENT '个人总结',
                    skills_json JSON COMMENT '专业技能列表JSON',
                    projects_json JSON COMMENT '项目经历列表JSON',
                    work_json JSON COMMENT '工作经历列表JSON',
                    education_json JSON COMMENT '主要教育经历JSON',
                    education_list_json JSON COMMENT '完整教育经历列表JSON',
                    photo_url MEDIUMTEXT COMMENT '简历照片访问地址',
                    photo_storage_key VARCHAR(500) NOT NULL DEFAULT '' COMMENT '简历照片存储键',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_generated_resume_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='当前生成简历数据表'
                """);
        addColumnIfMissing("generated_resume", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy' COMMENT '所属用户ID'");
        addColumnIfMissing("generated_resume", "photo_url", "VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '简历照片访问地址'");
        sql.execute("ALTER TABLE generated_resume MODIFY COLUMN photo_url MEDIUMTEXT COMMENT '简历照片访问地址'");
        addColumnIfMissing("generated_resume", "photo_storage_key", "VARCHAR(500) NOT NULL DEFAULT '' COMMENT '简历照片存储键'");
        addColumnIfMissing("generated_resume", "education_list_json", "JSON COMMENT '完整教育经历列表JSON'");
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_document (
                    id VARCHAR(64) PRIMARY KEY COMMENT '简历文件主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    name VARCHAR(180) NOT NULL DEFAULT '' COMMENT '简历名称',
                    position VARCHAR(160) NOT NULL DEFAULT '' COMMENT '对应目标岗位',
                    template_title VARCHAR(80) NOT NULL DEFAULT '' COMMENT '使用的简历模板名称',
                    file_name VARCHAR(220) NOT NULL DEFAULT '' COMMENT '简历文件名称',
                    storage_type VARCHAR(30) NOT NULL DEFAULT '' COMMENT '文件存储类型',
                    storage_key VARCHAR(500) NOT NULL DEFAULT '' COMMENT '文件存储键',
                    file_url VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '文件访问地址',
                    public_visible TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否公开展示',
                    view_count INT NOT NULL DEFAULT 0 COMMENT '简历浏览次数',
                    source_type VARCHAR(30) NOT NULL DEFAULT 'generated' COMMENT '简历来源类型',
                    content_type VARCHAR(120) NOT NULL DEFAULT 'application/pdf' COMMENT '文件媒体类型',
                    raw_text MEDIUMTEXT COMMENT '上传简历提取的原始文本',
                    review_json JSON COMMENT 'AI评分与建议JSON',
                    resume_json JSON COMMENT '简历结构化内容JSON',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_resume_document_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='简历文件归档表'
                """);
        addColumnIfMissing("resume_document", "user_id", "VARCHAR(64) NOT NULL DEFAULT 'legacy' COMMENT '所属用户ID'");
        addColumnIfMissing("resume_document", "public_visible", "TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否公开展示'");
        addColumnIfMissing("resume_document", "view_count", "INT NOT NULL DEFAULT 0 COMMENT '简历浏览次数'");
        addColumnIfMissing("resume_document", "source_type", "VARCHAR(30) NOT NULL DEFAULT 'generated' COMMENT '简历来源类型'");
        addColumnIfMissing("resume_document", "content_type", "VARCHAR(120) NOT NULL DEFAULT 'application/pdf' COMMENT '文件媒体类型'");
        addColumnIfMissing("resume_document", "raw_text", "MEDIUMTEXT COMMENT '上传简历提取的原始文本'");
        addColumnIfMissing("resume_document", "review_json", "JSON COMMENT 'AI评分与建议JSON'");
        addIndexIfMissing(
                "resume_document",
                "idx_resume_document_user_created",
                "user_id, created_at"
        );
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_generation_task (
                    id VARCHAR(64) PRIMARY KEY COMMENT '生成任务主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '所属用户ID',
                    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED' COMMENT '任务状态',
                    stage VARCHAR(30) NOT NULL DEFAULT 'content' COMMENT '当前处理阶段',
                    progress INT NOT NULL DEFAULT 0 COMMENT '任务进度百分比',
                    message VARCHAR(500) NOT NULL DEFAULT '' COMMENT '任务状态说明',
                    error_message TEXT COMMENT '任务失败原因',
                    resume_id VARCHAR(64) NOT NULL DEFAULT '' COMMENT '生成后的简历文件ID',
                    template_title VARCHAR(80) NOT NULL DEFAULT '' COMMENT '使用的简历模板名称',
                    target_role VARCHAR(160) NOT NULL DEFAULT '' COMMENT '本次投递目标岗位',
                    answers_json JSON COMMENT '生成引导问答JSON',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_resume_generation_task_user (user_id, created_at),
                    KEY idx_resume_generation_task_status (status, updated_at)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='异步简历生成任务表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_rag_chunk (
                    id VARCHAR(64) PRIMARY KEY COMMENT '知识分块主键ID',
                    user_id VARCHAR(64) NOT NULL DEFAULT 'system' COMMENT '所属用户ID或系统标识',
                    scope VARCHAR(30) NOT NULL DEFAULT 'system' COMMENT '知识可见范围',
                    source_type VARCHAR(40) NOT NULL DEFAULT '' COMMENT '知识来源类型',
                    source_key VARCHAR(160) NOT NULL DEFAULT '' COMMENT '知识来源业务键',
                    title VARCHAR(180) NOT NULL DEFAULT '' COMMENT '知识分块标题',
                    content MEDIUMTEXT COMMENT '知识分块正文',
                    embedding_json JSON COMMENT '向量嵌入数据JSON',
                    metadata_json JSON COMMENT '知识元数据JSON',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_resume_rag_visible (scope, user_id),
                    KEY idx_resume_rag_source (user_id, source_type, source_key)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='简历知识库分块表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS community_resume_reaction (
                    resume_id VARCHAR(64) NOT NULL COMMENT '被互动的简历文件ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '发起互动的用户ID',
                    reaction_type VARCHAR(20) NOT NULL COMMENT '互动类型',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    PRIMARY KEY (resume_id, user_id, reaction_type),
                    KEY idx_community_reaction_resume (resume_id),
                    KEY idx_community_reaction_user (user_id, reaction_type)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='社区简历互动表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS community_resume_comment (
                    id VARCHAR(64) PRIMARY KEY COMMENT '评论主键ID',
                    resume_id VARCHAR(64) NOT NULL COMMENT '被评论的简历文件ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '评论用户ID',
                    content TEXT COMMENT '评论内容',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_community_comment_resume (resume_id, created_at),
                    KEY idx_community_comment_user (user_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='社区简历评论表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS app_notification (
                    id VARCHAR(64) PRIMARY KEY COMMENT '通知主键ID',
                    user_id VARCHAR(64) NOT NULL COMMENT '通知接收用户ID',
                    actor_user_id VARCHAR(64) NOT NULL DEFAULT '' COMMENT '通知触发用户ID',
                    actor_name VARCHAR(80) NOT NULL DEFAULT '' COMMENT '通知触发用户名称',
                    resume_id VARCHAR(64) NOT NULL DEFAULT '' COMMENT '关联简历文件ID',
                    resume_name VARCHAR(180) NOT NULL DEFAULT '' COMMENT '关联简历名称',
                    notification_type VARCHAR(30) NOT NULL DEFAULT '' COMMENT '通知类型',
                    title VARCHAR(160) NOT NULL DEFAULT '' COMMENT '通知标题',
                    content VARCHAR(500) NOT NULL DEFAULT '' COMMENT '通知内容',
                    read_flag TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已读',
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    KEY idx_app_notification_user (user_id, read_flag, created_at),
                    KEY idx_app_notification_resume (resume_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户通知表'
                """);
        sql.execute("""
                CREATE TABLE IF NOT EXISTS resume_contact_access (
                    id VARCHAR(64) PRIMARY KEY COMMENT '联系方式申请主键ID',
                    resume_id VARCHAR(64) NOT NULL COMMENT '关联简历文件ID',
                    owner_user_id VARCHAR(64) NOT NULL COMMENT '简历所有者用户ID',
                    viewer_user_id VARCHAR(64) NOT NULL COMMENT '联系方式申请用户ID',
                    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '申请处理状态',
                    requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
                    approved_at TIMESTAMP NULL COMMENT '批准时间',
                    UNIQUE KEY uk_resume_contact_viewer (resume_id, viewer_user_id),
                    KEY idx_resume_contact_owner (owner_user_id, status),
                    KEY idx_resume_contact_viewer (viewer_user_id, resume_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='简历联系方式查看申请表'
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

    private void addSingleColumnIndexIfMissing(String tableName, String indexName, String columnName) {
        Integer count = sql.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.statistics
                        WHERE table_schema = DATABASE()
                          AND table_name = ?
                          AND column_name = ?
                        """,
                Integer.class,
                tableName,
                columnName
        );
        if (count == null || count == 0) {
            sql.execute("ALTER TABLE " + tableName + " ADD INDEX " + indexName + " (" + columnName + ")");
        }
    }

    private void dropForeignKeyIfExists(String tableName, String constraintName) {
        Integer count = sql.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.table_constraints
                        WHERE table_schema = DATABASE()
                          AND table_name = ?
                          AND constraint_name = ?
                          AND constraint_type = 'FOREIGN KEY'
                        """,
                Integer.class,
                tableName,
                constraintName
        );
        if (count != null && count > 0) {
            sql.execute("ALTER TABLE " + tableName + " DROP FOREIGN KEY " + constraintName);
        }
    }

    private void renameIndexIfNeeded(String tableName, String oldIndexName, String newIndexName) {
        Integer oldIndexCount = sql.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.statistics
                        WHERE table_schema = DATABASE()
                          AND table_name = ?
                          AND index_name = ?
                        """,
                Integer.class,
                tableName,
                oldIndexName
        );
        if (oldIndexCount == null || oldIndexCount == 0) {
            return;
        }
        Integer newIndexCount = sql.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.statistics
                        WHERE table_schema = DATABASE()
                          AND table_name = ?
                          AND index_name = ?
                        """,
                Integer.class,
                tableName,
                newIndexName
        );
        if (newIndexCount == null || newIndexCount == 0) {
            sql.execute("ALTER TABLE " + tableName + " RENAME INDEX " + oldIndexName + " TO " + newIndexName);
        } else {
            sql.execute("ALTER TABLE " + tableName + " DROP INDEX " + oldIndexName);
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
