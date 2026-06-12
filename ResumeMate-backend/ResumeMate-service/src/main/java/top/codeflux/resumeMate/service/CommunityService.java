package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityCommentRequest;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityResume;
import top.codeflux.resumeMate.persistence.CommunityRepository;

import java.util.List;

@Service
public class CommunityService {

    private final CommunityRepository communityRepository;

    public CommunityService(CommunityRepository communityRepository) {
        this.communityRepository = communityRepository;
    }

    public List<CommunityResume> getPublicResumes() {
        return communityRepository.findPublicResumes();
    }

    public CommunityResume getPublicResume(String resumeId) {
        return communityRepository.findPublicResumeById(resumeId);
    }

    public CommunityResume toggleLike(String resumeId) {
        return communityRepository.toggleReaction(resumeId, "LIKE");
    }

    public CommunityResume toggleFavorite(String resumeId) {
        return communityRepository.toggleReaction(resumeId, "FAVORITE");
    }

    public CommunityResume addComment(String resumeId, CommunityCommentRequest request) {
        return communityRepository.addComment(resumeId, request == null ? "" : request.content());
    }
}
