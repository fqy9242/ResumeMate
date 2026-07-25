package top.codeflux.resumeMate.service;

public record ResumeReviewEvent(String resumeId, String userId, int attempts) {

    public ResumeReviewEvent(String resumeId, String userId) {
        this(resumeId, userId, 0);
    }

    public ResumeReviewEvent nextAttempt() {
        return new ResumeReviewEvent(resumeId, userId, attempts + 1);
    }
}
