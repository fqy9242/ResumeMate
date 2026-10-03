package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import top.codeflux.resumeMate.domain.DashboardAnalytics;
import top.codeflux.resumeMate.persistence.DashboardAnalyticsRepository;
import top.codeflux.resumeMate.persistence.DashboardAnalyticsRepository.ResumeFact;
import top.codeflux.resumeMate.persistence.DashboardAnalyticsRepository.TaskFact;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardAnalyticsServiceTest {

    @Mock
    private DashboardAnalyticsRepository repository;

    @InjectMocks
    private DashboardAnalyticsService service;

    @Test
    void aggregatesEveryBusinessStatusAndRealResumeDimension() {
        when(repository.findResumeFacts(any(), any())).thenReturn(resumeFacts());
        when(repository.findTaskFacts(any(), any())).thenReturn(taskFacts());

        DashboardAnalytics analytics = service.getAnalytics(
                "2026-01-01",
                "2026-12-31",
                "ALL",
                "ALL",
                "ALL"
        );

        assertThat(analytics.taskStatuses())
                .extracting(DashboardAnalytics.DashboardBreakdown::key)
                .containsExactly("QUEUED", "PROCESSING", "COMPLETED", "FAILED");
        assertThat(analytics.taskStatuses())
                .extracting(DashboardAnalytics.DashboardBreakdown::value)
                .containsExactly(1L, 1L, 1L, 1L);
        assertThat(analytics.departments())
                .extracting(DashboardAnalytics.DashboardBreakdown::value)
                .containsExactly(1L, 1L, 1L, 1L, 0L);
        assertThat(analytics.sources())
                .extracting(DashboardAnalytics.DashboardBreakdown::value)
                .containsExactly(2L, 2L);
        assertThat(analytics.scoreBands())
                .extracting(DashboardAnalytics.DashboardBreakdown::value)
                .containsExactly(1L, 1L, 0L, 1L, 1L, 0L);
        assertThat(analytics.metrics()).extracting(DashboardAnalytics.DashboardMetric::key)
                .containsExactly("RESUMES", "SCORE", "SUCCESS_RATE", "ENGAGEMENT");
        assertThat(analytics.activities()).hasSize(8);
    }

    @Test
    void appliesStatusAndDepartmentFiltersToTheSameDataset() {
        when(repository.findResumeFacts(any(), any())).thenReturn(resumeFacts());
        when(repository.findTaskFacts(any(), any())).thenReturn(taskFacts());

        DashboardAnalytics analytics = service.getAnalytics(
                "2026-01-01",
                "2026-12-31",
                "FAILED",
                "SUPPORT",
                "ALL"
        );

        assertThat(analytics.metrics().get(0).value()).isEqualTo("1");
        assertThat(analytics.taskStatuses())
                .extracting(DashboardAnalytics.DashboardBreakdown::value)
                .containsExactly(0L, 0L, 0L, 1L);
        assertThat(analytics.departments())
                .extracting(DashboardAnalytics.DashboardBreakdown::value)
                .containsExactly(0L, 0L, 0L, 1L, 0L);
        assertThat(analytics.sources())
                .extracting(DashboardAnalytics.DashboardBreakdown::value)
                .containsExactly(0L, 1L);
    }

    private List<ResumeFact> resumeFacts() {
        return List.of(
                resume("resume-tech", "Java后端开发工程师", "generated", true, 88, 120, 8, 4, 1),
                resume("resume-product", "产品经理", "uploaded", false, 72, 0, 0, 0, 2),
                resume("resume-operation", "新媒体运营", "generated", true, null, 35, 3, 2, 3),
                resume("resume-support", "人力资源专员", "uploaded", false, 56, 0, 0, 0, 4)
        );
    }

    private List<TaskFact> taskFacts() {
        return List.of(
                task("task-queued", "QUEUED", "", "Java后端开发工程师", 1),
                task("task-processing", "PROCESSING", "", "产品经理", 2),
                task("task-completed", "COMPLETED", "resume-operation", "新媒体运营", 3),
                task("task-failed", "FAILED", "resume-support", "人力资源专员", 4)
        );
    }

    private ResumeFact resume(
            String id,
            String position,
            String source,
            boolean publicVisible,
            Integer score,
            int views,
            int reactions,
            int comments,
            int month
    ) {
        LocalDateTime createdAt = LocalDateTime.of(2026, month, 10, 9, 30);
        return new ResumeFact(
                id,
                position + "求职简历",
                position,
                "简洁模板",
                source,
                publicVisible,
                views,
                score,
                reactions,
                comments,
                createdAt,
                createdAt.plusDays(1)
        );
    }

    private TaskFact task(String id, String status, String resumeId, String targetRole, int month) {
        LocalDateTime createdAt = LocalDateTime.of(2026, month, 12, 14, 0);
        return new TaskFact(
                id,
                status,
                "content",
                "COMPLETED".equals(status) ? 100 : 45,
                resumeId,
                "技术岗模板",
                targetRole,
                createdAt,
                createdAt.plusMinutes(12)
        );
    }
}
