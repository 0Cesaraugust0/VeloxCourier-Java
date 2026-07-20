package pe.velox.courier.security;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import pe.velox.courier.domain.UserAccount;
import pe.velox.courier.web.JsonCodec;

@ApplicationScoped
public class TokenService {
    private static final Duration TTL = Duration.ofHours(8);

    @Inject
    JsonCodec json;

    private byte[] secret;

    @PostConstruct
    void initialize() {
        String configured = firstNonBlank(System.getProperty("velox.token.secret"),
                System.getenv("VELOX_TOKEN_SECRET"), System.getenv("AUTH_SECRET"));
        if (configured != null) {
            secret = configured.getBytes(StandardCharsets.UTF_8);
            return;
        }
        secret = new byte[32];
        new SecureRandom().nextBytes(secret);
    }

    public String create(UserAccount account) {
        long expiration = System.currentTimeMillis() + TTL.toMillis();
        var payload = json.mapper().createObjectNode()
                .put("sub", account.getId())
                .put("nombre", account.getNombre())
                .put("email", account.getEmail())
                .put("rol", account.getRol())
                .put("exp", expiration);
        if (account.getIdMotorizado() != null) payload.put("id_motorizado", account.getIdMotorizado());
        if (account.getIdTienda() != null) payload.put("id_tienda", account.getIdTienda());
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.write(payload).getBytes(StandardCharsets.UTF_8));
        return encoded + "." + sign(encoded);
    }

    public AuthenticatedUser verify(String token) {
        if (token == null) return null;
        String[] parts = token.split("\\.", -1);
        if (parts.length != 2) return null;
        byte[] provided;
        byte[] expected;
        try {
            provided = Base64.getUrlDecoder().decode(parts[1]);
            expected = Base64.getUrlDecoder().decode(sign(parts[0]));
        } catch (IllegalArgumentException error) {
            return null;
        }
        if (!MessageDigest.isEqual(provided, expected)) return null;
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(parts[0]);
            JsonNode data = json.mapper().readTree(decoded);
            long expiresAt = data.path("exp").asLong(0);
            if (expiresAt <= System.currentTimeMillis()) return null;
            return new AuthenticatedUser(
                    data.path("sub").asInt(),
                    data.path("nombre").asText(),
                    data.path("email").asText(),
                    data.path("rol").asText(),
                    data.has("id_motorizado") ? data.get("id_motorizado").asInt() : null,
                    data.has("id_tienda") ? data.get("id_tienda").asInt() : null,
                    expiresAt
            );
        } catch (Exception error) {
            return null;
        }
    }

    private String sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception error) {
            throw new IllegalStateException("No se pudo firmar el token", error);
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) if (value != null && !value.isBlank()) return value;
        return null;
    }
}
