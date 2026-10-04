package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeReview;
import top.codeflux.resumeMate.persistence.ResumeDocumentRepository;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeReviewDispatcherTest {

    @Test
    void duplicateEventsOnlyRunOneReview() throws Exception {
        ResumeReviewQueue queue = mock(ResumeReviewQueue.class);
        ResumeAiService resumeAiService = mock(ResumeAiService.class);
        ResumeDataService resumeDataService = mock(ResumeDataService.class);
        ResumeReviewDispatcher dispatcher = new ResumeReviewDispatcher(queue, resumeAiService, resumeDataService);
        CountDownLatch firstReview = new CountDownLatch(1);
        when(resumeDataService.claimResumeReview("resume-1", "user-1")).thenReturn(true, false);
        doAnswer(invocation -> {
            firstReview.countDown();
            return new ResumeReview("AI模型返回", 80, "完成", List.of(), List.of(), List.of());
        }).when(resumeAiService).reviewResumeInBackground("resume-1");

        ResumeReviewEvent event = new ResumeReviewEvent("resume-1", "user-1");
        dispatcher.submit(event);
        dispatcher.submit(event);

        assertThat(firstReview.await(2, TimeUnit.SECONDS)).isTrue();
        Thread.sleep(300);
        verify(resumeAiService, times(1)).reviewResumeInBackground("resume-1");
    }

    @Test
    void consumerRecoversPendingReviewsAfterRestart() {
        ResumeReviewQueue queue = mock(ResumeReviewQueue.class);
        ResumeReviewDispatcher dispatcher = mock(ResumeReviewDispatcher.class);
        ResumeDataService resumeDataService = mock(ResumeDataService.class);
        when(resumeDataService.recoverPendingResumeReviews()).thenReturn(List.of(
                new ResumeDocumentRepository.PendingReview("resume-1", "user-1"),
                new ResumeDocumentRepository.PendingReview("resume-2", "user-2")
        ));

        ResumeReviewConsumer consumer = new ResumeReviewConsumer(queue, dispatcher, resumeDataService);
        consumer.recoverAfterRestart();

        verify(dispatcher).dispatch("resume-1", "user-1");
        verify(dispatcher).dispatch("resume-2", "user-2");
    }
}
