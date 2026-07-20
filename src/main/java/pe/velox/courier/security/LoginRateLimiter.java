package pe.velox.courier.security;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class LoginRateLimiter {
    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_MS = Duration.ofMinutes(15).toMillis();
    private final Map<String, Window> attempts = new ConcurrentHashMap<>();

    public long registerAndGetRetryAfter(String key) {
        long now = System.currentTimeMillis();
        Window window = attempts.compute(key, (ignored, current) -> {
            if (current == null || current.resetAt <= now) return new Window(1, now + WINDOW_MS);
            return new Window(current.count + 1, current.resetAt);
        });
        if (window.count <= MAX_ATTEMPTS) return 0;
        return Math.max(1, (window.resetAt - now + 999) / 1000);
    }

    public void clear(String key) {
        attempts.remove(key);
    }

    private record Window(int count, long resetAt) { }
}
