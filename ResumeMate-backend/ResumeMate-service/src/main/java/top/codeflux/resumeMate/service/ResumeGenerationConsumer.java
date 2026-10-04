package top.codeflux.resumeMate.service;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.persistence.ResumeGenerationTaskRepository;

@Service
@ConditionalOnProperty(name = "resumemate.background.enabled", havingValue = "true", matchIfMissing = true)
public class ResumeGenerationConsumer {

    private final ResumeGenerationQueue queue;
    private final ResumeGenerationDispatcher dispatcher;
    private final ResumeGenerationTaskRepository taskRepository;

    public ResumeGenerationConsumer(
            ResumeGenerationQueue queue,
            ResumeGenerationDispatcher dispatcher,
            ResumeGenerationTaskRepository taskRepository
    ) {
        this.queue = queue;
        this.dispatcher = dispatcher;
        this.taskRepository = taskRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverAfterRestart() {
        taskRepository.recoverInterruptedTasks().forEach(task -> dispatcher.dispatch(task.taskId(), task.userId()));
    }

    @Scheduled(fixedDelayString = "${resumemate.redis.mq.poll-delay-ms:2000}")
    public void drain() {
        for (int i = 0; i < 2; i++) {
            var event = queue.poll();
            if (event.isEmpty()) {
                return;
            }
            dispatcher.submit(event.get());
        }
    }
}
