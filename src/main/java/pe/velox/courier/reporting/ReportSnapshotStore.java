package pe.velox.courier.reporting;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class ReportSnapshotStore {
    private static final long TTL_MILLIS = Duration.ofMinutes(15).toMillis();
    private final Map<String, Snapshot> reports = new ConcurrentHashMap<>();

    public void put(String id, Map<String, Object> report) {
        purgeExpired();
        reports.put(id, new Snapshot(report, System.currentTimeMillis() + TTL_MILLIS));
    }

    public Map<String, Object> get(String id) {
        Snapshot snapshot = reports.get(id);
        if (snapshot == null || snapshot.expiresAt < System.currentTimeMillis()) {
            reports.remove(id);
            return null;
        }
        return snapshot.report;
    }

    private void purgeExpired() {
        long now = System.currentTimeMillis();
        reports.entrySet().removeIf(entry -> entry.getValue().expiresAt < now);
    }

    private record Snapshot(Map<String, Object> report, long expiresAt) { }
}
