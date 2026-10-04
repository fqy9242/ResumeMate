package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.persistence.CurrentUserContext;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
public class ResumeReviewDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ResumeReviewDispatcher.class);
    private static final int MAX_ATTEMPTS = 2;

    private final ResumeReviewQueue queue;
    private final ResumeAiService resumeAiService;
    private final ResumeDataService resumeDataService;

    public ResumeReviewDispatcher(
            ResumeReviewQueue queue,
            ResumeAiService resumeAiService,
            ResumeDataService resumeDataService
    ) {
        this.queue = queue;
        this.resumeAiService = resumeAiService;
        this.resumeDataService = resumeDataService;
    }

    public void dispatch(String resumeId, String userId) {
        ResumeReviewEvent event = new ResumeReviewEvent(resumeId, userId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enqueue(event);
                }
            });
            return;
        }
        enqueue(event);
    }

    private void enqueue(ResumeReviewEvent event) {
        if (!queue.publish(event)) {
            submit(event);
        }
    }

    public void submit(ResumeReviewEvent event) {
        if (event == null) {
            return;
        }
        CompletableFuture.runAsync(() -> process(event));
    }

    private void process(ResumeReviewEvent event) {
        CurrentUserContext.setUserId(event.userId());
        try {
            if (!resumeDataService.claimResumeReview(event.resumeId(), event.userId())) {
                log.debug("Skipped duplicate or stale resume review event: {}", event.resumeId());
                return;
            }
            resumeAiService.reviewResumeInBackground(event.resumeId());
        } catch (RuntimeException error) {
            if (event.attempts() < MAX_ATTEMPTS
                    && resumeDataService.requeueResumeReview(event.resumeId(), event.userId())) {
                ResumeReviewEvent retry = event.nextAttempt();
                if (!queue.requeue(retry)) {
                    submit(retry);
                }
                log.warn("Resume review task failed and was requeued: {}", event.resumeId());
                return;
            }
            saveFailure(event);
            log.error("Resume review task failed permanently: {}", event.resumeId(), error);
        } finally {
            CurrentUserContext.clear();
        }
    }

    private void saveFailure(ResumeReviewEvent event) {
        try {
            resumeDataService.failResumeReview(event.resumeId(), event.userId(), new ResumeReview(
                    "异步评分失败",
                    0,
                    "评分任务未完成，请稍后点击 AI 评分重试。",
                    List.of(),
                    List.of("当前评分任务执行失败，请确认 AI 服务或简历内容可正常读取。"),
                    List.of("本次结果未生成有效分数。")
            ));
        } catch (RuntimeException saveError) {
            log.error("Failed to persist resume review failure state: {}", event.resumeId(), saveError);
        }
    }
}
