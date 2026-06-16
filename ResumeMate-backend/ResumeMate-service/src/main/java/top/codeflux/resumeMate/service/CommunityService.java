package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityCommentRequest;
import top.codeflux.resumeMate.domain.ResumeModels.CommunityResume;
import top.codeflux.resumeMate.persistence.CommunityRepository;
import top.codeflux.resumeMate.persistence.CurrentUserContext;

import java.time.Duration;
import java.util.List;

@Service
public class CommunityService {

    private static final TypeReference<List<CommunityResume>> COMMUNITY_RESUME_LIST_TYPE = new TypeReference<>() {
    };

    private final CommunityRepository communityRepository;
    private final CommunityNotificationQueue communityNotificationQueue;
    private final RedisSupportService redisSupportService;
    private final Duration cacheTtl;

    public CommunityService(
            CommunityRepository communityRepository,
            CommunityNotificationQueue communityNotificationQueue,
            RedisSupportService redisSupportService,
            @Value("${resumemate.redis.cache-ttl-seconds:60}") long cacheTtlSeconds
    ) {
        this.communityRepository = communityRepository;
        this.communityNotificationQueue = communityNotificationQueue;
        this.redisSupportService = redisSupportService;
        this.cacheTtl = Duration.ofSeconds(Math.max(1, cacheTtlSeconds));
    }

    public List<CommunityResume> getPublicResumes() {
        String userId = CurrentUserContext.requiredUserId();
        String key = "community:public-resumes:" + userId;
        return redisSupportService.getJson(key, COMMUNITY_RESUME_LIST_TYPE)
                .orElseGet(() -> {
                    List<CommunityResume> resumes = communityRepository.findPublicResumes();
                    redisSupportService.setJson(key, resumes, cacheTtl);
                    return resumes;
                });
    }

    public CommunityResume getPublicResume(String resumeId) {
        return communityRepository.findPublicResumeById(resumeId);
    }

    public CommunityResume toggleLike(String resumeId) {
        return toggleReaction(resumeId, "LIKE");
    }

    public CommunityResume toggleFavorite(String resumeId) {
        return toggleReaction(resumeId, "FAVORITE");
    }

    public CommunityResume addComment(String resumeId, CommunityCommentRequest request) {
        String actorUserId = CurrentUserContext.requiredUserId();
        CommunityResume resume = communityRepository.addComment(resumeId, request == null ? "" : request.content());
        invalidateCommunityCache();
        communityNotificationQueue.publish(resumeId, actorUserId, "COMMENT");
        return resume;
    }

    private CommunityResume toggleReaction(String resumeId, String type) {
        String actorUserId = CurrentUserContext.requiredUserId();
        CommunityRepository.CommunityReactionChange change = communityRepository.toggleReaction(resumeId, type);
        invalidateCommunityCache();
        if (change.created()) {
            communityNotificationQueue.publish(resumeId, actorUserId, type);
        }
        return change.resume();
    }

    private void invalidateCommunityCache() {
        redisSupportService.deleteByPrefix("community:public-resumes:");
    }
}
