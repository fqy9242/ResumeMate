package top.codeflux.resumeMate.service;

public record ResumeGenerationEvent(String taskId, String userId, int attempts) {

    public ResumeGenerationEvent(String taskId, String userId) {
        this(taskId, userId, 0);
    }

    public ResumeGenerationEvent nextAttempt() {
        return new ResumeGenerationEvent(taskId, userId, attempts + 1);
    }
}
