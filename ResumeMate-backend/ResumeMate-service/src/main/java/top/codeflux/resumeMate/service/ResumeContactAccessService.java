package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeContactAccess;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.NotificationRepository;
import top.codeflux.resumeMate.persistence.ResumeContactAccessRepository;
import top.codeflux.resumeMate.persistence.ResumeContactAccessRepository.AccessState;
import top.codeflux.resumeMate.persistence.ResumeContactAccessRepository.ContactRequest;
import top.codeflux.resumeMate.persistence.ResumeContactAccessRepository.PublicTarget;

@Service
public class ResumeContactAccessService {

    private static final String CONTACT_REQUEST_TYPE = "CONTACT_REQUEST";

    private final ResumeContactAccessRepository accessRepository;
    private final NotificationRepository notificationRepository;
    private final CommunityNotificationQueue notificationQueue;
    private final RedisSupportService redisSupportService;

    public ResumeContactAccessService(
            ResumeContactAccessRepository accessRepository,
            NotificationRepository notificationRepository,
            CommunityNotificationQueue notificationQueue,
            RedisSupportService redisSupportService
    ) {
        this.accessRepository = accessRepository;
        this.notificationRepository = notificationRepository;
        this.notificationQueue = notificationQueue;
        this.redisSupportService = redisSupportService;
    }

    public ResumeContactAccess getStatus(String resumeId) {
        PublicTarget target = publicTarget(resumeId);
        return CurrentUserContext.currentUserId()
                .map(userId -> toResponse(accessRepository.findState(resumeId, userId, target.ownerId()), true))
                .orElseGet(() -> new ResumeContactAccess(false, false, false, false, "登录后可以请求查看联系方式。"));
    }

    public boolean canViewContacts(String resumeId) {
        PublicTarget target = publicTarget(resumeId);
        return CurrentUserContext.currentUserId()
                .map(userId -> {
                    AccessState state = accessRepository.findState(resumeId, userId, target.ownerId());
                    return state.owner() || state.granted();
                })
                .orElse(false);
    }

    public ResumeContactAccess request(String resumeId) {
        String viewerId = CurrentUserContext.requiredUserId();
        PublicTarget target = publicTarget(resumeId);
        AccessState current = accessRepository.findState(resumeId, viewerId, target.ownerId());
        if (current.owner() || current.granted()) {
            return toResponse(current, true);
        }
        ResumeContactAccessRepository.RequestResult result = accessRepository.request(resumeId, target.ownerId(), viewerId);
        if (result.shouldNotify()) {
            notificationQueue.publish(resumeId, viewerId, CONTACT_REQUEST_TYPE);
        }
        return new ResumeContactAccess(true, false, true, false,
                "联系方式查看请求已发送，请等待简历作者同意。" );
    }

    public ResumeContactAccess approve(String resumeId, String notificationId) {
        String ownerId = CurrentUserContext.requiredUserId();
        PublicTarget target = publicTarget(resumeId);
        if (!target.ownerId().equals(ownerId)) {
            throw new IllegalArgumentException("只有简历作者可以授权查看联系方式");
        }
        ContactRequest request = accessRepository.findPendingRequest(notificationId, ownerId, resumeId)
                .orElseThrow(() -> new IllegalArgumentException("联系方式请求不存在或已经处理"));
        accessRepository.approve(request);
        notificationRepository.markRead(notificationId);
        redisSupportService.delete("notifications:unread:" + ownerId);
        redisSupportService.delete("notifications:list:" + ownerId);
        return new ResumeContactAccess(true, true, false, true, "已同意查看联系方式。" );
    }

    public void deleteForResume(String resumeId) {
        accessRepository.deleteForResume(resumeId);
    }

    private PublicTarget publicTarget(String resumeId) {
        return accessRepository.findPublicTarget(resumeId)
                .orElseThrow(() -> new IllegalArgumentException("该简历未公开或不存在"));
    }

    private ResumeContactAccess toResponse(AccessState state, boolean authenticated) {
        if (state.owner()) {
            return new ResumeContactAccess(authenticated, true, false, true, "你是简历作者，可以查看联系方式。" );
        }
        if (state.granted()) {
            return new ResumeContactAccess(authenticated, false, true, true, "已获得联系方式查看权限。" );
        }
        if (state.requested()) {
            return new ResumeContactAccess(authenticated, false, true, false, "联系方式查看请求已发送，请等待简历作者同意。" );
        }
        return new ResumeContactAccess(authenticated, false, false, false, "可以请求查看联系方式。" );
    }
}
