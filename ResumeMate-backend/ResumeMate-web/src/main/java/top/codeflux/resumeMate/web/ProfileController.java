package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.service.ResumeDataService;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ResumeDataService resumeDataService;

    public ProfileController(ResumeDataService resumeDataService) {
        this.resumeDataService = resumeDataService;
    }

    @GetMapping
    public ApiResponse<PersonalProfile> getProfile() {
        return ApiResponse.ok(resumeDataService.getProfile());
    }

    @PutMapping
    public ApiResponse<PersonalProfile> saveProfile(@RequestBody PersonalProfile request) {
        return ApiResponse.ok(resumeDataService.saveProfile(request));
    }
}
