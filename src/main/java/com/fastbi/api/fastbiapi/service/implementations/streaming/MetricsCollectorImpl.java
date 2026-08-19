package com.fastbi.api.fastbiapi.service.implementations.streaming;

import org.springframework.stereotype.Service;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
public class MetricsCollectorImpl {

    private final ConcurrentLinkedQueue<MetricSnapshot> requestQueue = new ConcurrentLinkedQueue<>();
    private final int MAX_QUEUE_SIZE = 10000;
    private final Map<String, AtomicLong> statusCodeCounts = new ConcurrentHashMap<>();
    private final Map<String, Long> pathCounts = new ConcurrentHashMap<>();
    private long startTime;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public MetricsCollectorImpl() {
        // Schedule snapshot publication every 5 seconds
        scheduler.scheduleAtFixedRate(this::publishSnapshot, 5, 5, TimeUnit.SECONDS);
    }

    private void publishSnapshot() {
        getAggregatedSnapshot();
    }

    public void recordRequest(String method, String path, int statusCode, long latencyMs) {
        MetricSnapshot snapshot = new MetricSnapshot(method, path, statusCode, latencyMs);

        // Maintain max size
        if (requestQueue.size() >= MAX_QUEUE_SIZE) {
            requestQueue.poll();
        }
        requestQueue.offer(snapshot);

        // Update status code counts
        statusCodeCounts.compute(String.valueOf(statusCode), (k, v) -> {
            if (v == null) {
                v = new AtomicLong();
            }
            v.incrementAndGet();
            return v;
        });

        // Update path counts
        pathCounts.compute(path, (k, v) -> {
            if (v == null) {
                v = 0L;
            }
            return v + 1;
        });
    }

    public List<MetricSnapshot> getMetricsSnapshot() {
        return new ArrayList<>(requestQueue);
    }

    public Map<String, Object> getAggregatedSnapshot() {
        Map<String, Object> snapshot = new HashMap<>();

        // Calculate percentiles
        List<Long> latencies = requestQueue.stream()
                .filter(s -> s.getLatencyMs() > 0)
                .map(MetricSnapshot::getLatencyMs)
                .collect(Collectors.toList());

        long totalRequests = requestQueue.size();
        long totalErrors = statusCodeCounts.entrySet().stream()
                .filter(entry -> {
                    try {
                        int code = Integer.parseInt(entry.getKey());
                        return code >= 400;
                    } catch (NumberFormatException e) {
                        return false;
                    }
                })
                .mapToLong(entry -> entry.getValue().get()).sum();

        long p50 = calculatePercentile(latencies, 50);
        long p95 = calculatePercentile(latencies, 95);
        long p99 = calculatePercentile(latencies, 99);

        snapshot.put("requests_per_minute", totalRequests / 12); // Approximate
        snapshot.put("error_rate", totalRequests > 0 ? (double) totalErrors / totalRequests : 0.0);
        snapshot.put("p50_latency_ms", p50);
        snapshot.put("p95_latency_ms", p95);
        snapshot.put("p99_latency_ms", p99);
        snapshot.put("active_connections", activeConnections());

        return snapshot;
    }

    private long calculatePercentile(List<Long> sortedValues, double percentile) {
        if (sortedValues.isEmpty()) {
            return 0L;
        }
        int index = (int) Math.ceil((percentile / 100.0) * sortedValues.size()) - 1;
        index = Math.max(0, Math.min(index, sortedValues.size() - 1));
        return sortedValues.get(index);
    }

    public int activeConnections() {
        // Return approximate active connection count
        return requestQueue.size();
    }

    public void shutdown() {
        scheduler.shutdown();
        try {
            scheduler.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static class MetricSnapshot {
        private final String method;
        private final String path;
        private final int statusCode;
        private final long latencyMs;
        private final LocalDateTime timestamp;

        public MetricSnapshot(String method, String path, int statusCode, long latencyMs) {
            this.method = method;
            this.path = path;
            this.statusCode = statusCode;
            this.latencyMs = latencyMs;
            this.timestamp = LocalDateTime.now();
        }

        public String getMethod() { return method; }
        public String getPath() { return path; }
        public int getStatusCode() { return statusCode; }
        public long getLatencyMs() { return latencyMs; }
        public LocalDateTime getTimestamp() { return timestamp; }
    }
}