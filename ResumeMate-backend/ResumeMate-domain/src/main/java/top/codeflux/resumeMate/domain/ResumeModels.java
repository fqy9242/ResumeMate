package top.codeflux.resumeMate.domain;

import java.util.List;

public final class ResumeModels {

    private ResumeModels() {
    }

    public record ProjectExperience(
            String id,
            String name,
            String role,
            String period,
            List<String> tags,
            String description,
            List<String> responsibilities,
            List<String> highlights
    ) {
    }

    public record SkillGroup(String title, String icon, String count, List<SkillItem> skills) {
    }

    public record SkillItem(String name, String level, int percent) {
    }

    public record SkillCommand(String category, String name, String level, Integer percent, String targetRole) {
    }

    public record TemplateOption(String title, String desc, String icon, boolean active) {
    }

    public record ResumeDocumentData(
            String name,
            String title,
            List<String> contacts,
            String summary,
            List<String> skills,
            List<ProjectItem> projects,
            List<WorkItem> work,
            Education education,
            List<Education> educations,
            String photoUrl,
            String photoStorageKey
    ) {
    }

    public record ProjectItem(String name, String role, String period, List<String> bullets) {
    }

    public record WorkItem(String company, String period, String role, List<String> bullets) {
    }

    public record Education(String school, String major, String period) {
    }

    public record EducationExperience(
            String id,
            String school,
            String major,
            String degree,
            String startDate,
            String endDate,
            String description
    ) {
    }

    public record HistoryRecord(
            String id,
            String name,
            String version,
            String target,
            int score,
            String status,
            String time,
            String icon,
            String tone,
            ResumeDocumentData resume
    ) {
    }

    public record ResumeArchive(
            String id,
            String name,
            String position,
            String templateTitle,
            String fileName,
            String storageType,
            String storageKey,
            String fileUrl,
            Boolean publicVisible,
            String sourceType,
            String contentType,
            ResumeReview review,
            String createdAt,
            String updatedAt,
            ResumeDocumentData resume,
            Integer viewCount,
            Integer likeCount,
            Integer favoriteCount,
            Integer commentCount
    ) {
    }

    public record ResumeShare(
            String resumeId,
            String url,
            String qrCodeImage
    ) {
    }

    public record ResumeContactAccess(
            boolean authenticated,
            boolean owner,
            boolean requested,
            boolean granted,
            String message
    ) {
    }

    public record CommunityResume(
            String id,
            String name,
            String position,
            String templateTitle,
            String fileName,
            String fileUrl,
            Boolean publicVisible,
            String sourceType,
            String contentType,
            ResumeReview review,
            String createdAt,
            String updatedAt,
            ResumeDocumentData resume,
            String ownerId,
            String ownerName,
            int likeCount,
            int favoriteCount,
            int commentCount,
            boolean liked,
            boolean favorited,
            List<CommunityComment> comments
    ) {
    }

    public record CommunityComment(
            String id,
            String resumeId,
            String userId,
            String username,
            String content,
            String createdAt,
            String updatedAt
    ) {
    }

    public record CommunityCommentRequest(String content) {
    }

    public record NotificationItem(
            String id,
            String type,
            String title,
            String content,
            String resumeId,
            String resumeName,
            String actorName,
            Boolean read,
            String createdAt
    ) {
    }

    public record ResumeReview(
            String source,
            int score,
            String headline,
            List<String> strengths,
            List<String> suggestions,
            List<String> risks
    ) {
    }

    public record ResumeKnowledgeChunk(
            String id,
            String userId,
            String scope,
            String sourceType,
            String sourceKey,
            String title,
            String content,
            List<Double> embedding,
            String metadata
    ) {
    }

    public record RelatedJob(
            String title,
            String company,
            String salary,
            String location,
            String experience,
            String education,
            List<String> tags,
            String source,
            String url
    ) {
    }

    public record RelatedJobResult(
            String source,
            String keyword,
            String searchUrl,
            String message,
            List<RelatedJob> jobs
    ) {
    }

    public record PersonalProfile(
            String name,
            String gender,
            String birthDate,
            String phone,
            String email,
            String education,
            String targetRole,
            String introduction,
            String photoUrl,
            String photoStorageType,
            String photoStorageKey,
            String photoContentType,
            String avatarUrl,
            String avatarStorageType,
            String avatarStorageKey,
            String avatarContentType
    ) {
    }
}
