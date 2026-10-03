package top.codeflux.resumeMate.domain;

import java.util.List;

public record DashboardAnalytics(
        DashboardPeriod period,
        DashboardFilterOptions filters,
        List<DashboardMetric> metrics,
        List<DashboardTrendPoint> trend,
        List<DashboardBreakdown> taskStatuses,
        List<DashboardBreakdown> departments,
        List<DashboardBreakdown> sources,
        List<DashboardBreakdown> scoreBands,
        List<DashboardActivity> activities,
        String updatedAt
) {

    public record DashboardPeriod(String from, String to, String bucket, String description) {
    }

    public record DashboardFilterOptions(
            List<DashboardOption> statuses,
            List<DashboardOption> departments,
            List<DashboardOption> sources
    ) {
    }

    public record DashboardOption(String value, String label) {
    }

    public record DashboardMetric(
            String key,
            String label,
            String value,
            String unit,
            String description,
            String tone
    ) {
    }

    public record DashboardTrendPoint(
            String label,
            String date,
            int generated,
            int uploaded,
            int completed,
            int failed
    ) {
    }

    public record DashboardBreakdown(String key, String label, long value) {
    }

    public record DashboardActivity(
            String id,
            String type,
            String title,
            String description,
            String status,
            String statusLabel,
            String occurredAt
    ) {
    }
}
