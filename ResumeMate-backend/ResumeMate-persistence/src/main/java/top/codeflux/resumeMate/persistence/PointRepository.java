package top.codeflux.resumeMate.persistence;

import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import top.codeflux.resumeMate.domain.PointModels.PointAccount;
import top.codeflux.resumeMate.domain.PointModels.PointTransaction;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;
import top.codeflux.resumeMate.persistence.mybatis.Row;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
@DependsOn("databaseSchemaInitializer")
public class PointRepository {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MybatisPlusTemplate sql;

    public PointRepository(MybatisPlusTemplate sql) {
        this.sql = sql;
    }

    @Transactional
    public void ensureAccount(String userId, int initialBalance) {
        if (!sql.query("SELECT id FROM point_account WHERE user_id = ? FOR UPDATE",
                (row, index) -> row.getString("id"), userId).isEmpty()) {
            return;
        }
        int inserted = sql.update(
                """
                        INSERT IGNORE INTO point_account
                            (id, user_id, balance, total_earned, total_spent)
                        VALUES (?, ?, ?, ?, 0)
                        """,
                "point-account-" + UUID.randomUUID(),
                userId,
                Math.max(0, initialBalance),
                Math.max(0, initialBalance)
        );
        if (inserted > 0 && initialBalance > 0) {
            insertTransaction(
                    userId,
                    initialBalance,
                    initialBalance,
                    "EARN",
                    "注册奖励",
                    "WELCOME",
                    "WELCOME"
            );
        }
    }

    public PointAccount findAccount(String userId) {
        return sql.queryForObject(
                """
                        SELECT balance, total_earned, total_spent
                        FROM point_account
                        WHERE user_id = ?
                        """,
                (rs, rowNum) -> new PointAccount(
                        rs.getInt("balance"),
                        rs.getInt("total_earned"),
                        rs.getInt("total_spent")
                ),
                userId
        );
    }

    @Transactional
    public boolean completeTask(
            String userId,
            String taskCode,
            String title,
            String description,
            int rewardPoints
    ) {
        lockAccount(userId);
        int inserted = sql.update(
                """
                        INSERT IGNORE INTO point_task
                            (id, user_id, task_code, title, description, reward_points, status, completed_at)
                        VALUES (?, ?, ?, ?, ?, ?, 'COMPLETED', CURRENT_TIMESTAMP)
                        """,
                "point-task-" + UUID.randomUUID(),
                userId,
                taskCode,
                title,
                description,
                Math.max(0, rewardPoints)
        );
        if (inserted == 0) {
            return false;
        }
        addPoints(
                userId,
                Math.max(0, rewardPoints),
                "EARN",
                title,
                "TASK",
                taskCode
        );
        return true;
    }

    @Transactional
    public void spendPoints(String userId, int points, String description, String referenceId) {
        int cost = Math.max(0, points);
        if (cost == 0) {
            return;
        }
        int updated = sql.update(
                """
                        UPDATE point_account
                        SET balance = balance - ?, total_spent = total_spent + ?, updated_at = CURRENT_TIMESTAMP
                        WHERE user_id = ? AND balance >= ?
                        """,
                cost,
                cost,
                userId,
                cost
        );
        if (updated == 0) {
            throw new IllegalStateException("积分不足：本次操作需要 " + cost + " 积分。请完成任务获取积分后重试。");
        }
        int balance = findAccount(userId).balance();
        insertTransaction(userId, -cost, balance, "SPEND", description, "SPEND", referenceId);
    }

    @Transactional
    public void addPoints(
            String userId,
            int points,
            String type,
            String description,
            String sourceCode,
            String referenceId
    ) {
        int amount = Math.max(0, points);
        if (amount == 0) {
            return;
        }
        lockAccount(userId);
        if (transactionExists(userId, sourceCode, referenceId)) {
            return;
        }
        int updated = sql.update(
                """
                        UPDATE point_account
                        SET balance = balance + ?, total_earned = total_earned + ?, updated_at = CURRENT_TIMESTAMP
                        WHERE user_id = ?
                        """,
                amount,
                amount,
                userId
        );
        if (updated == 0) {
            throw new IllegalStateException("积分账户不存在");
        }
        int balance = findAccount(userId).balance();
        insertTransaction(userId, amount, balance, type, description, sourceCode, referenceId);
    }

    @Transactional
    public int addCommunityPoints(
            String userId,
            int points,
            int dailyLimit,
            String description,
            String sourceCode,
            String referenceId
    ) {
        int amount = Math.max(0, points);
        int limit = Math.max(0, dailyLimit);
        if (amount == 0 || limit == 0) {
            return 0;
        }
        PointAccount account = lockAccount(userId);
        if (transactionExists(userId, sourceCode, referenceId)) {
            return 0;
        }
        // A locking read sees committed rewards even under an earlier REPEATABLE_READ snapshot.
        Integer earnedToday = sql.queryForObject(
                """
                        SELECT COALESCE(SUM(amount), 0)
                        FROM point_transaction
                        WHERE user_id = ?
                          AND source_code LIKE 'COMMUNITY_%_RECEIVED'
                          AND amount > 0
                          AND created_at >= CURRENT_DATE()
                        FOR UPDATE
                        """,
                Integer.class,
                userId
        );
        int remaining = Math.max(0, limit - (earnedToday == null ? 0 : earnedToday));
        int granted = Math.min(amount, remaining);
        if (granted == 0) {
            return 0;
        }
        int updated = sql.update(
                """
                        UPDATE point_account
                        SET balance = balance + ?, total_earned = total_earned + ?, updated_at = CURRENT_TIMESTAMP
                        WHERE user_id = ?
                        """,
                granted,
                granted,
                userId
        );
        if (updated == 0) {
            throw new IllegalStateException("积分账户不存在");
        }
        insertTransaction(userId, granted, account.balance() + granted, "EARN", description, sourceCode, referenceId);
        return granted;
    }

    public Set<String> findCompletedTaskCodes(String userId) {
        return new LinkedHashSet<>(sql.query(
                """
                        SELECT task_code
                        FROM point_task
                        WHERE user_id = ? AND status = 'COMPLETED'
                        ORDER BY completed_at DESC
                        """,
                (rs, rowNum) -> rs.getString("task_code"),
                userId
        ));
    }

    public List<PointTransaction> findRecentTransactions(String userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return sql.query(
                """
                        SELECT id, amount, balance_after, transaction_type, description, created_at
                        FROM point_transaction
                        WHERE user_id = ?
                        ORDER BY created_at DESC
                        LIMIT """ + " " + safeLimit,
                (rs, rowNum) -> new PointTransaction(
                        rs.getString("id"),
                        rs.getInt("amount"),
                        rs.getInt("balance_after"),
                        rs.getString("transaction_type"),
                        rs.getString("description"),
                        format(rs.getDateTime("created_at"))
                ),
                userId
        );
    }

    private boolean transactionExists(String userId, String sourceCode, String referenceId) {
        return !sql.query(
                """
                        SELECT id
                        FROM point_transaction
                        WHERE user_id = ? AND source_code = ? AND reference_id = ?
                        FOR UPDATE
                        """,
                (row, index) -> row.getString("id"),
                userId,
                sourceCode,
                referenceId
        ).isEmpty();
    }

    private PointAccount lockAccount(String userId) {
        return sql.query("SELECT balance, total_earned, total_spent FROM point_account WHERE user_id = ? FOR UPDATE",
                (row, index) -> new PointAccount(row.getInt("balance"), row.getInt("total_earned"), row.getInt("total_spent")),
                userId).stream().findFirst().orElseThrow(() -> new IllegalStateException("积分账户不存在"));
    }

    private void insertTransaction(
            String userId,
            int amount,
            int balanceAfter,
            String type,
            String description,
            String sourceCode,
            String referenceId
    ) {
        sql.update(
                """
                        INSERT INTO point_transaction
                            (id, user_id, amount, balance_after, transaction_type, description, source_code, reference_id)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                "point-transaction-" + UUID.randomUUID(),
                userId,
                amount,
                balanceAfter,
                type,
                description,
                sourceCode,
                referenceId
        );
    }

    private String format(LocalDateTime value) {
        return value == null ? "" : value.format(TIME_FORMATTER);
    }
}
