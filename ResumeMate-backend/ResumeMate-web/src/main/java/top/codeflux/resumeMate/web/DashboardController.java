package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.DashboardData;
import top.codeflux.resumeMate.service.ResumeDataService;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final ResumeDataService resumeDataService;

    public DashboardController(ResumeDataService resumeDataService) {
        this.resumeDataService = resumeDataService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<DashboardData> getDashboard() {
        return ApiResponse.ok(resumeDataService.getDashboard());
    }
}
