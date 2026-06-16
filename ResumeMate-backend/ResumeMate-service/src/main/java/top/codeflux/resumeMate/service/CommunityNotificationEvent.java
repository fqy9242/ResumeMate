package top.codeflux.resumeMate.service;

public record CommunityNotificationEvent(
        String resumeId,
        String actorUserId,
        String type
) {
}
