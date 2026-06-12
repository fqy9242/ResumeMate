package top.codeflux.resumeMate.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates simple image captchas and validates them by id.
 * Codes are single-use and expire after a short TTL.
 */
@Service
public class CaptchaService {

    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int CODE_LENGTH = 4;
    private static final int WIDTH = 120;
    private static final int HEIGHT = 44;
    private static final long TTL_SECONDS = 180;
    private static final int MAX_ENTRIES = 5000;

    private final java.security.SecureRandom random = new java.security.SecureRandom();
    private final Map<String, CaptchaEntry> store = new ConcurrentHashMap<>();
    private final boolean enabled;

    public CaptchaService(
            @Value("${resumemate.auth.captcha-enabled:${RESUMEMATE_AUTH_CAPTCHA_ENABLED:true}}") boolean enabled
    ) {
        this.enabled = enabled;
    }

    public CaptchaResult generate() {
        purgeExpired();
        String code = randomCode();
        String id = UUID.randomUUID().toString();
        store.put(id, new CaptchaEntry(code, Instant.now().plus(TTL_SECONDS, ChronoUnit.SECONDS)));
        return new CaptchaResult(id, render(code));
    }

    /**
     * Validates the supplied code against the stored captcha. Always consumes the captcha
     * (whether or not it matched) so each image can only be attempted once.
     * When captcha is disabled (e.g. tests), validation always passes.
     */
    public boolean validate(String captchaId, String captchaCode) {
        if (!enabled) {
            return true;
        }
        if (captchaId == null || captchaCode == null) {
            return false;
        }
        CaptchaEntry entry = store.remove(captchaId);
        if (entry == null || entry.expiresAt().isBefore(Instant.now())) {
            return false;
        }
        return entry.code().equalsIgnoreCase(captchaCode.trim());
    }

    private String randomCode() {
        StringBuilder builder = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            builder.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return builder.toString();
    }

    private String render(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Background
        g.setColor(new Color(247, 249, 252));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Interference lines
        for (int i = 0; i < 5; i++) {
            g.setColor(new Color(180 + random.nextInt(60), 190 + random.nextInt(60), 210 + random.nextInt(45)));
            g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT), random.nextInt(WIDTH), random.nextInt(HEIGHT));
        }

        // Characters
        Font font = new Font("Arial", Font.BOLD, 28);
        g.setFont(font);
        int x = 14;
        for (int i = 0; i < code.length(); i++) {
            g.setColor(new Color(20 + random.nextInt(90), 60 + random.nextInt(90), 150 + random.nextInt(80)));
            double angle = (random.nextDouble() - 0.5) * 0.5;
            g.rotate(angle, x, HEIGHT / 2.0);
            g.drawString(String.valueOf(code.charAt(i)), x, 32);
            g.rotate(-angle, x, HEIGHT / 2.0);
            x += 24;
        }

        // Noise dots
        for (int i = 0; i < 40; i++) {
            g.setColor(new Color(random.nextInt(200), random.nextInt(200), random.nextInt(220)));
            g.fillOval(random.nextInt(WIDTH), random.nextInt(HEIGHT), 2, 2);
        }
        g.dispose();

        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException error) {
            throw new UncheckedIOException("Failed to render captcha image", error);
        }
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        store.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
        if (store.size() > MAX_ENTRIES) {
            store.clear();
        }
    }

    private record CaptchaEntry(String code, Instant expiresAt) {
    }

    public record CaptchaResult(String captchaId, String image) {
    }
}
