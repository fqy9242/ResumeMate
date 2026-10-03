package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.DashboardAnalytics;
import top.codeflux.resumeMate.domain.DashboardData;
import top.codeflux.resumeMate.service.DashboardAnalyticsService;
import top.codeflux.resumeMate.service.ResumeDataService;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final ResumeDataService resumeDataService;
    private final DashboardAnalyticsService dashboardAnalyticsService;

    public DashboardController(
            ResumeDataService resumeDataService,
            DashboardAnalyticsService dashboardAnalyticsService
    ) {
        this.resumeDataService = resumeDataService;
        this.dashboardAnalyticsService = dashboardAnalyticsService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<DashboardData> getDashboard() {
        return ApiResponse.ok(resumeDataService.getDashboard());
    }

    @GetMapping("/dashboard/analytics")
    public ApiResponse<DashboardAnalytics> getDashboardAnalytics(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String department,
            @RequestParam(defaultValue = "ALL") String source
    ) {
        return ApiResponse.ok(dashboardAnalyticsService.getAnalytics(from, to, status, department, source));
    }
}
