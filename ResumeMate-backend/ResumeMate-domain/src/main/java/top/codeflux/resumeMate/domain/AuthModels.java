package top.codeflux.resumeMate.domain;

public final class AuthModels {

    private AuthModels() {
    }

    public record UserAccount(
            String id,
            String username,
            String passwordHash,
            String createdAt,
            String updatedAt
    ) {
    }
}
