package top.codeflux.resumeMate.service;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "resumemate.background.enabled", havingValue = "true", matchIfMissing = true)
public class ResumeReviewConsumer {

    private final ResumeReviewQueue queue;
    private final ResumeReviewDispatcher dispatcher;
    private final ResumeDataService resumeDataService;

    public ResumeReviewConsumer(
            ResumeReviewQueue queue,
            ResumeReviewDispatcher dispatcher,
            ResumeDataService resumeDataService
    ) {
        this.queue = queue;
        this.dispatcher = dispatcher;
        this.resumeDataService = resumeDataService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverAfterRestart() {
        resumeDataService.recoverPendingResumeReviews()
                .forEach(review -> dispatcher.dispatch(review.resumeId(), review.userId()));
    }

    @Scheduled(fixedDelayString = "${resumemate.redis.mq.poll-delay-ms:2000}")
    public void drain() {
        for (int i = 0; i < 10; i++) {
            var event = queue.poll();
            if (event.isEmpty()) {
                return;
            }
            dispatcher.submit(event.get());
        }
    }
}
