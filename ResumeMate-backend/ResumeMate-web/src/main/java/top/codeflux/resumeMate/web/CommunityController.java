package top.codeflux.resumeMate.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityCommentRequest;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityResume;
import top.codeflux.resumeMate.service.CommunityService;

import java.util.List;

@RestController
@RequestMapping("/api/community")
public class CommunityController {

    private final CommunityService communityService;

    public CommunityController(CommunityService communityService) {
        this.communityService = communityService;
    }

    @GetMapping("/resumes")
    public ApiResponse<List<CommunityResume>> getPublicResumes() {
        return ApiResponse.ok(communityService.getPublicResumes());
    }

    @GetMapping("/resumes/{id}")
    public ApiResponse<CommunityResume> getPublicResume(@PathVariable String id) {
        return ApiResponse.ok(communityService.getPublicResume(id));
    }

    @PostMapping("/resumes/{id}/like")
    public ApiResponse<CommunityResume> toggleLike(@PathVariable String id) {
        return ApiResponse.ok(communityService.toggleLike(id));
    }

    @PostMapping("/resumes/{id}/favorite")
    public ApiResponse<CommunityResume> toggleFavorite(@PathVariable String id) {
        return ApiResponse.ok(communityService.toggleFavorite(id));
    }

    @PostMapping("/resumes/{id}/comments")
    public ApiResponse<CommunityResume> addComment(@PathVariable String id, @RequestBody CommunityCommentRequest request) {
        return ApiResponse.ok(communityService.addComment(id, request));
    }
}
