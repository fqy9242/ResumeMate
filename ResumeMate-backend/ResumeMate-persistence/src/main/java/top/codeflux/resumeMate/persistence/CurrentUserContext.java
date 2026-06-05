package top.codeflux.resumeMate.persistence;

import java.util.Optional;

public final class CurrentUserContext {

    private static final ThreadLocal<String> CURRENT_USER_ID = new ThreadLocal<>();

    private CurrentUserContext() {
    }

    public static void setUserId(String userId) {
        CURRENT_USER_ID.set(userId == null ? "" : userId.trim());
    }

    public static String requiredUserId() {
        String userId = CURRENT_USER_ID.get();
        if (userId == null || userId.isBlank()) {
            throw new IllegalStateException("No authenticated user in current request");
        }
        return userId;
    }

    public static Optional<String> currentUserId() {
        String userId = CURRENT_USER_ID.get();
        if (userId == null || userId.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(userId);
    }

    public static void clear() {
        CURRENT_USER_ID.remove();
    }
}
