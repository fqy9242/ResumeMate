package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.AuthModels.UserAccount;
import top.codeflux.resumeMate.persistence.UserAccountRepository;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_@.+-]{3,64}$");
    private static final int PASSWORD_MIN_LENGTH = 6;
    private static final int PBKDF2_ITERATIONS = 120_000;
    private static final int PBKDF2_KEY_LENGTH = 256;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final TypeReference<AuthSession> AUTH_SESSION_TYPE = new TypeReference<>() {
    };

    private final UserAccountRepository userAccountRepository;
    private final RedisSupportService redisSupportService;
    private final PointService pointService;
    private final long tokenTtlMinutes;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public AuthService(
            UserAccountRepository userAccountRepository,
            RedisSupportService redisSupportService,
            PointService pointService,
            @Value("${resumemate.auth.token-ttl-minutes:${RESUMEMATE_AUTH_TOKEN_TTL_MINUTES:720}}") long tokenTtlMinutes
    ) {
        this.userAccountRepository = userAccountRepository;
        this.redisSupportService = redisSupportService;
        this.pointService = pointService;
        this.tokenTtlMinutes = Math.max(1, tokenTtlMinutes);
    }

    public AuthSession login(String candidateUsername, String candidatePassword) {
        String normalizedUsername = normalizeUsername(candidateUsername);
        Optional<UserAccount> userAccount = userAccountRepository.findByUsername(normalizedUsername);
        if (userAccount.isPresent() && verifyPassword(candidatePassword, userAccount.get().passwordHash())) {
            AuthSession session = issueSession(userAccount.get());
            pointService.tryRewardTaskForUser(userAccount.get().id(), "DAILY_LOGIN");
            return session;
        }
        throw new IllegalArgumentException("账号或密码错误");
    }

    public AuthSession register(String candidateUsername, String candidatePassword) {
        String normalizedUsername = normalizeUsername(candidateUsername);
        validateUsername(normalizedUsername);
        validatePassword(candidatePassword);
        if (userAccountRepository.existsByUsername(normalizedUsername)) {
            throw new IllegalArgumentException("账号已存在");
        }
        UserAccount saved = userAccountRepository.save(new UserAccount(
                "user-" + UUID.randomUUID(),
                normalizedUsername,
                hashPassword(candidatePassword),
                "",
                ""
        ));
        return issueSession(saved);
    }

    public boolean isValid(String authorizationHeader) {
        return resolveSession(authorizationHeader).isPresent();
    }

    public Optional<AuthSession> resolveSession(String authorizationHeader) {
        String token = extractToken(authorizationHeader);
        if (token == null) {
            return Optional.empty();
        }
        AuthSession session = sessions.get(token);
        if (session == null) {
            session = redisSupportService.getJson(sessionKey(token), AUTH_SESSION_TYPE).orElse(null);
            if (session != null) {
                sessions.put(token, session);
            }
        }
        if (session == null) {
            return Optional.empty();
        }
        if (Instant.parse(session.expiresAt()).isBefore(Instant.now())) {
            sessions.remove(token);
            redisSupportService.delete(sessionKey(token));
            return Optional.empty();
        }
        return Optional.of(session);
    }

    public void logout(String authorizationHeader) {
        String token = extractToken(authorizationHeader);
        if (token != null) {
            sessions.remove(token);
            redisSupportService.delete(sessionKey(token));
        }
    }

    private AuthSession issueSession(UserAccount userAccount) {
        Instant expiresAt = Instant.now().plus(tokenTtlMinutes, ChronoUnit.MINUTES);
        AuthSession session = new AuthSession(
                UUID.randomUUID().toString(),
                userAccount.id(),
                userAccount.username(),
                expiresAt.toString()
        );
        sessions.put(session.token(), session);
        redisSupportService.setJson(sessionKey(session.token()), session, Duration.ofMinutes(tokenTtlMinutes));
        return session;
    }

    private String sessionKey(String token) {
        return "auth:session:" + token;
    }

    private void validateUsername(String value) {
        if (!USERNAME_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("账号需为3-64位字母、数字、下划线、邮箱符号或手机号");
        }
    }

    private void validatePassword(String value) {
        if (value == null || value.length() < PASSWORD_MIN_LENGTH) {
            throw new IllegalArgumentException("密码至少需要6位");
        }
    }

    private String hashPassword(String password) {
        byte[] salt = new byte[16];
        SECURE_RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(password, salt, PBKDF2_ITERATIONS);
        return "pbkdf2$" + PBKDF2_ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    private boolean verifyPassword(String password, String encoded) {
        String[] parts = encoded == null ? new String[0] : encoded.split("\\$");
        if (parts.length != 4 || !"pbkdf2".equals(parts[0])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(password, salt, iterations);
            return java.security.MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private byte[] pbkdf2(String password, byte[] salt, int iterations) {
        try {
            KeySpec spec = new PBEKeySpec(
                    password == null ? new char[0] : password.toCharArray(),
                    salt,
                    iterations,
                    PBKDF2_KEY_LENGTH
            );
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException error) {
            throw new IllegalStateException("Password hashing is unavailable", error);
        }
    }

    private String extractToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return null;
        }
        return authorizationHeader.substring("Bearer ".length()).trim();
    }

    private String normalizeUsername(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    public record AuthSession(String token, String userId, String username, String expiresAt) {
    }
}
