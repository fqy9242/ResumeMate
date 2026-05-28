package top.codeflux.resumeMate.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private final String username;
    private final String password;
    private final long tokenTtlMinutes;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public AuthService(
            @Value("${resumemate.auth.username:${RESUMEMATE_AUTH_USERNAME:admin}}") String username,
            @Value("${resumemate.auth.password:${RESUMEMATE_AUTH_PASSWORD:123456}}") String password,
            @Value("${resumemate.auth.token-ttl-minutes:${RESUMEMATE_AUTH_TOKEN_TTL_MINUTES:720}}") long tokenTtlMinutes
    ) {
        this.username = username;
        this.password = password;
        this.tokenTtlMinutes = tokenTtlMinutes;
    }

    public AuthSession login(String candidateUsername, String candidatePassword) {
        if (!username.equals(candidateUsername) || !password.equals(candidatePassword)) {
            throw new IllegalArgumentException("账号或密码错误");
        }
        Instant expiresAt = Instant.now().plus(tokenTtlMinutes, ChronoUnit.MINUTES);
        AuthSession session = new AuthSession(UUID.randomUUID().toString(), username, expiresAt.toString());
        sessions.put(session.token(), session);
        return session;
    }

    public boolean isValid(String authorizationHeader) {
        String token = extractToken(authorizationHeader);
        if (token == null) {
            return false;
        }
        AuthSession session = sessions.get(token);
        if (session == null) {
            return false;
        }
        if (Instant.parse(session.expiresAt()).isBefore(Instant.now())) {
            sessions.remove(token);
            return false;
        }
        return true;
    }

    public void logout(String authorizationHeader) {
        String token = extractToken(authorizationHeader);
        if (token != null) {
            sessions.remove(token);
        }
    }

    private String extractToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return null;
        }
        return authorizationHeader.substring("Bearer ".length()).trim();
    }

    public record AuthSession(String token, String username, String expiresAt) {
    }
}
