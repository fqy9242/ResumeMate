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
            String createdAt,
            String updatedAt,
            ResumeDocumentData resume
    ) {
    }

    public record ResumeShare(
            String resumeId,
            String url,
            String qrCodeImage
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
            String photoContentType
    ) {
    }
}
