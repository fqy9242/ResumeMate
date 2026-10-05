package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.assertj.core.api.Assertions.assertThat;

// Optional public-site availability probe; search entries are not counted as job details.
@EnabledIfSystemProperty(named = "resumemate.jobs.live-test", matches = "true")
@Timeout(90)
class LiveJobSearchIT {
    @Test
    void publicProvidersReturnWithinBudgetAndReportActualDetailCount() {
        BossJobCrawlerService service = new BossJobCrawlerService(true, "100010000", true,
                System.getenv("JINA_API_KEY"), 45);
        long started = System.nanoTime();
        var result = service.findRelatedJobs("Java后端开发工程师", 5);
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;
        long detailCount = result.jobs().stream().filter(job -> !job.tags().contains("搜索入口")).count();
        System.out.printf("Live job search: source=%s, details=%d, entries=%d, elapsedMs=%d%n",
                result.source(), detailCount, result.jobs().size() - detailCount, elapsedMs);
        if (detailCount == 0) {
            System.out.println("Public job-site availability NOT verified: only search entries were returned.");
        }
        assertThat(elapsedMs).isLessThan(60_000L);
        assertThat(result.jobs()).isNotEmpty();
    }
}
