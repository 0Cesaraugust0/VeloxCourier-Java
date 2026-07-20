package pe.velox.courier.monitoring;

import jakarta.enterprise.context.ApplicationScoped;
import java.lang.management.ManagementFactory;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

@ApplicationScoped
public class ApplicationMetrics {
    private final LongAdder requests = new LongAdder();
    private final LongAdder errors = new LongAdder();
    private final LongAdder totalNanos = new LongAdder();
    private final AtomicLong active = new AtomicLong();

    public void start() { requests.increment(); active.incrementAndGet(); }
    public void finish(long nanos, int status) {
        active.decrementAndGet(); totalNanos.add(nanos); if (status >= 500) errors.increment();
    }

    public String prometheus() {
        long count = requests.sum();
        double seconds = totalNanos.sum() / 1_000_000_000.0;
        long memory = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
        return "# HELP velox_http_requests_total Solicitudes HTTP procesadas\n"
                + "# TYPE velox_http_requests_total counter\nvelox_http_requests_total " + count + "\n"
                + "# HELP velox_http_errors_total Respuestas HTTP 5xx\n"
                + "# TYPE velox_http_errors_total counter\nvelox_http_errors_total " + errors.sum() + "\n"
                + "# HELP velox_http_active_requests Solicitudes en curso\n"
                + "# TYPE velox_http_active_requests gauge\nvelox_http_active_requests " + active.get() + "\n"
                + "# HELP velox_http_request_duration_seconds_sum Tiempo acumulado de solicitudes\n"
                + "# TYPE velox_http_request_duration_seconds_sum counter\nvelox_http_request_duration_seconds_sum " + seconds + "\n"
                + "# HELP velox_process_resident_memory_bytes Memoria JVM utilizada\n"
                + "# TYPE velox_process_resident_memory_bytes gauge\nvelox_process_resident_memory_bytes " + memory + "\n"
                + "# HELP velox_process_uptime_seconds Tiempo activo JVM\n"
                + "# TYPE velox_process_uptime_seconds gauge\nvelox_process_uptime_seconds " + uptime + "\n";
    }
}
