package top.codeflux.resumeMate.web;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.ResumeModels.EducationExperience;
import top.codeflux.resumeMate.domain.ResumeModels.PersonalProfile;
import top.codeflux.resumeMate.service.ResumeDataService;

import java.util.List;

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

    @PostMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PersonalProfile> uploadPhoto(@RequestParam("file") MultipartFile file) throws java.io.IOException {
        return ApiResponse.ok(resumeDataService.saveProfilePhoto(
                file.getBytes(),
                file.getOriginalFilename(),
                file.getContentType()
        ));
    }

    @GetMapping(value = "/photo")
    public ResponseEntity<byte[]> getPhoto() {
        PersonalProfile profile = resumeDataService.getProfile();
        String contentType = profile.photoContentType() == null || profile.photoContentType().isBlank()
                ? MediaType.IMAGE_JPEG_VALUE
                : profile.photoContentType();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .body(resumeDataService.readProfilePhoto());
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PersonalProfile> uploadAvatar(@RequestParam("file") MultipartFile file) throws java.io.IOException {
        return ApiResponse.ok(resumeDataService.saveProfileAvatar(
                file.getBytes(),
                file.getOriginalFilename(),
                file.getContentType()
        ));
    }

    @GetMapping(value = "/avatar")
    public ResponseEntity<byte[]> getAvatar() {
        PersonalProfile profile = resumeDataService.getProfile();
        String contentType = profile.avatarContentType() == null || profile.avatarContentType().isBlank()
                ? MediaType.IMAGE_JPEG_VALUE
                : profile.avatarContentType();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .body(resumeDataService.readProfileAvatar());
    }

    @GetMapping("/education")
    public ApiResponse<List<EducationExperience>> getEducation() {
        return ApiResponse.ok(resumeDataService.getEducations());
    }

    @PutMapping("/education")
    public ApiResponse<List<EducationExperience>> saveEducation(@RequestBody List<EducationExperience> request) {
        return ApiResponse.ok(resumeDataService.saveEducations(request));
    }
}
