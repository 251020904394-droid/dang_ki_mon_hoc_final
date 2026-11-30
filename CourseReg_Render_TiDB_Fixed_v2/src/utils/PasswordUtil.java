package utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Tiện ích băm mật khẩu SHA-256 và đối chiếu an toàn. */
public final class PasswordUtil {
    private PasswordUtil() { }

    public static String sha256(String raw) {
        if (raw == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(raw.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể băm mật khẩu", e);
        }
    }

    public static boolean matches(String rawInput, String stored) {
        if (rawInput == null || stored == null) return false;
        String clean = rawInput.trim();
        return stored.equals(clean) || stored.equalsIgnoreCase(sha256(clean));
    }
}
