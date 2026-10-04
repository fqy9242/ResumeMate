package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.AiModels.GenerateResumeRequest;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationResult;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationTask;
import top.codeflux.resumeMate.domain.ResumeModels.HistoryRecord;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.ResumeGenerationTaskRepository;

import java.util.concurrent.CompletableFuture;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class ResumeGenerationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ResumeGenerationDispatcher.class);
    private static final int MAX_ATTEMPTS = 1;

    private final ResumeGenerationQueue queue;
    private final ResumeGenerationTaskRepository taskRepository;
    private final ResumeAiService resumeAiService;
    private final ResumeDataService resumeDataService;
    private final NotificationEmailService notificationEmailService;
    private final PointService pointService;

    public ResumeGenerationDispatcher(
            ResumeGenerationQueue queue,
            ResumeGenerationTaskRepository taskRepository,
            ResumeAiService resumeAiService,
            ResumeDataService resumeDataService,
            NotificationEmailService notificationEmailService,
            PointService pointService
    ) {
        this.queue = queue;
        this.taskRepository = taskRepository;
        this.resumeAiService = resumeAiService;
        this.resumeDataService = resumeDataService;
        this.notificationEmailService = notificationEmailService;
        this.pointService = pointService;
    }

    public void dispatch(String taskId, String userId) {
        ResumeGenerationEvent event = new ResumeGenerationEvent(taskId, userId);
        if (!queue.publish(event)) {
            submit(event);
        }
    }

    public void submit(ResumeGenerationEvent event) {
        if (event == null) {
            return;
        }
        CompletableFuture.runAsync(() -> process(event));
    }

    private void process(ResumeGenerationEvent event) {
        CurrentUserContext.setUserId(event.userId());
        try {
            ResumeGenerationTask task = taskRepository.findById(event.taskId())
                    .orElseThrow(() -> new IllegalArgumentException("简历生成任务不存在"));
            if (!taskRepository.claimForProcessing(task.id(), event.userId())) {
                log.info("Resume generation task was already claimed: {}", event.taskId());
                return;
            }
            ResumeGenerationResult result;
            if (task.resumeId() != null && !task.resumeId().isBlank()) {
                var archive = resumeDataService.getResumeArchive(task.resumeId());
                result = new ResumeGenerationResult(archive.resume(), archive.review(), archive.id());
                log.info("Resuming generation task {} from saved resume {}", task.id(), archive.id());
            } else {
                GenerateResumeRequest request = new GenerateResumeRequest(
                        task.templateTitle(), task.targetRole(), task.answers()
                );
                result = resumeAiService.generateResume(
                        request,
                        progress -> taskRepository.updateProgress(
                                task.id(), "PROCESSING", progress.stage(), progress.progress(), progress.message(), "", ""
                        )
                );
            }
            if (result == null || result.archiveId() == null || result.archiveId().isBlank()) {
                throw new IllegalStateException("简历生成未返回保存记录");
            }
            taskRepository.updateProgress(
                    task.id(), "PROCESSING", "review", 92,
                    "简历已经保存，正在根据目标岗位完成 AI 评定。", "", result.archiveId()
            );
            ResumeReview review = null;
            try {
                review = resumeAiService.reviewResumeInBackground(result.archiveId());
            } catch (RuntimeException reviewError) {
                log.warn("Resume generation review failed, generation remains completed: {}", result.archiveId(), reviewError);
            }
            try {
                resumeDataService.saveHistoryRecord(new HistoryRecord(
                        "history-" + task.id(),
                        result.resume() == null ? "" : result.resume().name(),
                        "V1.0 • AI生成版",
                        task.targetRole(),
                        review == null ? 0 : review.score(),
                        "已完成",
                        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                        "document",
                        "blue",
                        result.resume()
                ));
            } catch (RuntimeException historyError) {
                log.warn("Resume generation completed but history record was not saved: {}", result.archiveId(), historyError);
            }
            taskRepository.updateProgress(
                    task.id(), "COMPLETED", "review", 100,
                    "简历已生成并保存，可以在“我的简历”中查看和下载。", "", result.archiveId()
            );
            try {
                notificationEmailService.sendResumeGenerationEmail(
                        event.userId(), result.archiveId(), task.targetRole()
                );
            } catch (RuntimeException mailError) {
                log.warn("Resume is completed but email could not be scheduled: {}", result.archiveId(), mailError);
            }
        } catch (RuntimeException error) {
            if (event.attempts() < MAX_ATTEMPTS) {
                String savedResumeId = taskRepository.findById(event.taskId())
                        .map(ResumeGenerationTask::resumeId).orElse("");
                // Make the task claimable before a consumer can receive the retry event.
                taskRepository.updateProgress(
                        event.taskId(), "QUEUED", "content", 0,
                        "AI 服务暂时响应异常，任务将自动重试。", safeErrorMessage(error), savedResumeId
                );
                ResumeGenerationEvent retry = event.nextAttempt();
                if (!queue.requeue(retry)) {
                    submit(retry);
                }
                log.warn("Resume generation task failed and was requeued: {}", event.taskId(), error);
            } else {
                taskRepository.updateProgress(
                        event.taskId(), "FAILED", "content", 0,
                        "简历生成失败，请查看原因后重试。", safeErrorMessage(error), ""
                );
                pointService.refund("RESUME_GENERATION", event.taskId(), "简历生成失败，积分已退回");
                log.error("Resume generation task failed permanently: {}", event.taskId(), error);
            }
        } finally {
            CurrentUserContext.clear();
        }
    }

    private String safeErrorMessage(Throwable error) {
        String message = error == null ? "" : error.getMessage();
        return message == null || message.isBlank() ? "后台任务执行失败" : message;
    }
}
