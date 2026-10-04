package top.codeflux.resumeMate.persistence;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import top.codeflux.resumeMate.persistence.mybatis.MybatisPlusTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "resumemate.upload.local.root-path=target/test-uploads",
        "resumemate.redis.enabled=false",
        "resumemate.redis.mq.enabled=false",
        "resumemate.rag.auto-seed=false",
        "resumemate.rag.auto-import=false",
        "spring.ai.openai.api-key="
})
class PointRepositoryConcurrencyTest {

    @Autowired
    private PointRepository points;
    @Autowired
    private MybatisPlusTemplate sql;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private String userId;

    @BeforeEach
    void createIsolatedAccount() {
        userId = "points-test-" + UUID.randomUUID();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> points.ensureAccount(userId, 100));
    }

    @AfterEach
    void removeOnlyTestRecords() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            sql.update("DELETE FROM point_transaction WHERE user_id = ?", userId);
            sql.update("DELETE FROM point_task WHERE user_id = ?", userId);
            sql.update("DELETE FROM point_account WHERE user_id = ?", userId);
        });
    }

    @Test
    void concurrentSpendsCannotOverdrawAccount() throws Exception {
        List<Integer> results = concurrently(16, index -> {
            try {
                new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                        points.spendPoints(userId, 20, "Concurrency test", "spend-" + index));
                return 1;
            } catch (IllegalStateException insufficientPoints) {
                return 0;
            }
        });

        assertThat(results.stream().mapToInt(Integer::intValue).sum()).isEqualTo(5);
        assertThat(points.findAccount(userId).balance()).isZero();
        assertThat(points.findAccount(userId).totalSpent()).isEqualTo(100);
    }

    @Test
    void dailyLimitIsRespectedEvenAfterAnEarlierRepeatableReadSnapshot() throws Exception {
        List<Integer> results = concurrently(16, index -> new TransactionTemplate(transactionManager).execute(status -> {
            // A caller can already have a snapshot before waiting for the account lock.
            points.findRecentTransactions(userId, 20);
            return points.addCommunityPoints(userId, 5, 50, "Comment reward",
                    "COMMUNITY_COMMENT_RECEIVED", "comment-" + index);
        }));

        assertThat(results.stream().mapToInt(Integer::intValue).sum()).isEqualTo(50);
        assertThat(points.findAccount(userId).balance()).isEqualTo(150);
    }

    @Test
    void repeatedRewardReferenceIsIdempotentUnderConcurrency() throws Exception {
        concurrently(16, index -> new TransactionTemplate(transactionManager).execute(status -> {
            points.addPoints(userId, 20, "REFUND", "Refund test", "REFUND_GENERATION", "same-task");
            return 1;
        }));

        assertThat(points.findAccount(userId).balance()).isEqualTo(120);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM point_transaction WHERE user_id = ? AND source_code = ?",
                Integer.class, userId, "REFUND_GENERATION")).isEqualTo(1);
    }

    @Test
    void taskRewardRollsBackTaskMarkerIfCreditFails() {
        sql.update("UPDATE point_account SET balance = ? WHERE user_id = ?", Integer.MAX_VALUE, userId);

        assertThatThrownBy(() -> points.completeTask(userId, "ROLLBACK_TEST", "Reward", "Credit failure", 20))
                .isInstanceOf(RuntimeException.class);
        assertThat(points.findCompletedTaskCodes(userId)).doesNotContain("ROLLBACK_TEST");
    }

    private List<Integer> concurrently(int count, IntFunction<Integer> action) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(8);
        CountDownLatch ready = new CountDownLatch(8);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int index = 0; index < count; index++) {
                int current = index;
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Test start timed out");
                    return action.apply(current);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
            return results;
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        }
    }
}
