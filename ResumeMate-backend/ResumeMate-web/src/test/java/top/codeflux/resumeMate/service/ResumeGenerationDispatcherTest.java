package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationResult;
import top.codeflux.resumeMate.domain.AiModels.ResumeGenerationTask;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.ResumeGenerationTaskRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ResumeGenerationDispatcherTest {

    private final ResumeGenerationQueue queue = mock(ResumeGenerationQueue.class);
    private final ResumeGenerationTaskRepository tasks = mock(ResumeGenerationTaskRepository.class);
    private final ResumeAiService ai = mock(ResumeAiService.class);
    private final ResumeDataService data = mock(ResumeDataService.class);
    private final NotificationEmailService email = mock(NotificationEmailService.class);
    private final PointService points = mock(PointService.class);
    private final ResumeGenerationDispatcher dispatcher = new ResumeGenerationDispatcher(queue, tasks, ai, data, email, points);

    @BeforeEach
    void setUp() {
        when(tasks.findById("task-1")).thenReturn(Optional.of(task("")));
        when(tasks.claimForProcessing("task-1", "user-1")).thenReturn(true);
        when(ai.generateResume(any(), any())).thenReturn(new ResumeGenerationResult(null, null, "resume-1"));
    }

    @Test
    void retryIsClaimableBeforeItIsPublished() {
        AtomicReference<String> status = new AtomicReference<>("PROCESSING");
        AtomicReference<String> statusAtPublish = new AtomicReference<>();
        doAnswer(invocation -> {
            status.set(invocation.getArgument(1));
            return null;
        }).when(tasks).updateProgress(anyString(), anyString(), anyString(), anyInt(), anyString(), anyString(), anyString());
        when(ai.generateResume(any(), any())).thenThrow(new IllegalStateException("AI temporarily unavailable"));
        when(queue.requeue(any())).thenAnswer(invocation -> {
            statusAtPublish.set(status.get());
            return true;
        });

        process();

        assertThat(statusAtPublish.get()).isEqualTo("QUEUED");
        verify(points, never()).refund(anyString(), anyString(), anyString());
        assertThat(CurrentUserContext.currentUserId()).isEmpty();
    }

    @Test
    void recoveredTaskContinuesFromSavedResumeInsteadOfGeneratingAgain() {
        when(tasks.findById("task-1")).thenReturn(Optional.of(task("resume-1")));
        when(data.getResumeArchive("resume-1")).thenReturn(new ResumeArchive(
                "resume-1", "Resume", "Java", "Template", "resume.pdf", "local", "resume-1/resume.pdf",
                "", false, "GENERATED", "application/pdf", null, "", "", null, 0, 0, 0, 0
        ));

        process();

        verify(ai, never()).generateResume(any(), any());
        verify(ai).reviewResumeInBackground("resume-1");
        verifyCompleted();
    }

    @Test
    void emailSchedulingFailureDoesNotInvalidateCompletedResume() {
        doThrow(new IllegalStateException("Mail executor unavailable"))
                .when(email).sendResumeGenerationEmail("user-1", "resume-1", "Java");

        process();

        verifyCompleted();
        verify(tasks, never()).updateProgress(anyString(), eq("FAILED"), anyString(), anyInt(), anyString(), anyString(), anyString());
        verify(points, never()).refund(anyString(), anyString(), anyString());
    }

    @Test
    void optionalReviewFailureStillLeavesDownloadableResume() {
        when(ai.reviewResumeInBackground("resume-1")).thenThrow(new IllegalStateException("Scoring unavailable"));

        process();

        verifyCompleted();
        verify(email).sendResumeGenerationEmail("user-1", "resume-1", "Java");
    }

    @Test
    void duplicateEventDoesNotGenerateOrRefund() {
        when(tasks.claimForProcessing("task-1", "user-1")).thenReturn(false);

        process();

        verifyNoInteractions(ai, points, email);
    }

    private ResumeGenerationTask task(String resumeId) {
        return new ResumeGenerationTask("task-1", "QUEUED", "content", 0, "", "", resumeId,
                "Template", "Java", List.of(), "", "");
    }

    private void process() {
        ReflectionTestUtils.invokeMethod(dispatcher, "process", new ResumeGenerationEvent("task-1", "user-1"));
    }

    private void verifyCompleted() {
        verify(tasks).updateProgress(eq("task-1"), eq("COMPLETED"), eq("review"), eq(100), anyString(), eq(""), eq("resume-1"));
    }
}
