package top.codeflux.resumeMate.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ResumeReviewConsumer {

    private final ResumeReviewQueue queue;
    private final ResumeReviewDispatcher dispatcher;

    public ResumeReviewConsumer(ResumeReviewQueue queue, ResumeReviewDispatcher dispatcher) {
        this.queue = queue;
        this.dispatcher = dispatcher;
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
