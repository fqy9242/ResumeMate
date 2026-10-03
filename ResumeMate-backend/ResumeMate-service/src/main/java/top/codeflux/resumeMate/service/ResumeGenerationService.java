package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import top.codeflux.resumeMate.domain.AiModels.GenerateResumeRequest;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationTask;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.ResumeGenerationTaskRepository;

import java.util.UUID;
import java.util.List;

@Service
public class ResumeGenerationService {

    private final ResumeGenerationTaskRepository taskRepository;
    private final ResumeGenerationDispatcher dispatcher;
    private final PointService pointService;

    public ResumeGenerationService(
            ResumeGenerationTaskRepository taskRepository,
            ResumeGenerationDispatcher dispatcher,
            PointService pointService
    ) {
        this.taskRepository = taskRepository;
        this.dispatcher = dispatcher;
        this.pointService = pointService;
    }

    public ResumeGenerationTask submit(GenerateResumeRequest request) {
        String taskId = "generation-" + UUID.randomUUID();
        String userId = CurrentUserContext.requiredUserId();
        pointService.spend("RESUME_GENERATION", "AI 生成简历", taskId);
        try {
            ResumeGenerationTask task = taskRepository.create(taskId, request);
            dispatchAfterCommit(task.id(), userId);
            return task;
        } catch (RuntimeException error) {
            pointService.refund("RESUME_GENERATION", taskId, "简历生成任务提交失败，积分已退回");
            throw error;
        }
    }

    public ResumeGenerationTask get(String taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("简历生成任务不存在"));
    }

    public List<ResumeGenerationTask> listRecent() {
        return taskRepository.findRecent(20);
    }

    private void dispatchAfterCommit(String taskId, String userId) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            dispatcher.dispatch(taskId, userId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                dispatcher.dispatch(taskId, userId);
            }
        });
    }
}
