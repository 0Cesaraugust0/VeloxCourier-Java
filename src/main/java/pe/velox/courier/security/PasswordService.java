package pe.velox.courier.security;

import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

@ApplicationScoped
public class PasswordService {
    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 15;
    private static final int CURRENT_ITERATIONS = 210_000;
    private static final int LEGACY_ITERATIONS = 100_000;
    private static final int KEY_BITS = 512;
    private static final SecureRandom RANDOM = new SecureRandom();

    public boolean isStrong(String password) {
        return password != null
                && password.length() >= MIN_LENGTH
                && password.length() <= MAX_LENGTH
                && password.chars().anyMatch(Character::isUpperCase)
                && password.chars().anyMatch(Character::isLowerCase)
                && password.chars().anyMatch(Character::isDigit)
                && password.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?].*");
    }

    public String hash(String password) {
        byte[] randomSalt = new byte[16];
        RANDOM.nextBytes(randomSalt);
        String salt = HexFormat.of().formatHex(randomSalt);
        return "pbkdf2$" + CURRENT_ITERATIONS + "$" + salt + "$"
                + HexFormat.of().formatHex(derive(password, salt, CURRENT_ITERATIONS));
    }

    public boolean verify(String password, String stored) {
        if (password == null || stored == null) return false;
        try {
            if (stored.startsWith("pbkdf2$")) {
                String[] parts = stored.split("\\$", -1);
                if (parts.length != 4) return false;
                int iterations = Integer.parseInt(parts[1]);
                if (iterations < LEGACY_ITERATIONS) return false;
                return constantTimeEquals(derive(password, parts[2], iterations), HexFormat.of().parseHex(parts[3]));
            }
            String[] legacy = stored.split(":", -1);
            return legacy.length == 2
                    && constantTimeEquals(derive(password, legacy[0], LEGACY_ITERATIONS),
                    HexFormat.of().parseHex(legacy[1]));
        } catch (Exception ignored) {
            return false;
        }
    }

    private byte[] derive(String password, String salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(),
                salt.getBytes(StandardCharsets.UTF_8), iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(spec).getEncoded();
        } catch (Exception error) {
            throw new IllegalStateException("No se pudo derivar la contrasena", error);
        } finally {
            spec.clearPassword();
        }
    }

    private boolean constantTimeEquals(byte[] left, byte[] right) {
        return MessageDigest.isEqual(left, right);
    }
}
