package io.janbalangue.poc;

import io.janbalangue.bulkhead.Bulkhead;
import io.janbalangue.bulkhead.BulkheadRejectedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.*;

@Service
public class DemoService {

    private final Bulkhead bulkhead;
    private final Stats stats;
    private final Random random = new Random();

    private final int minDelayMs;
    private final int maxDelayMs;
    private final double failureRate;

    // Registry so UI can cancel in-flight operations by id.
    private final ConcurrentMap<String, CompletableFuture<Map<String, Object>>> inFlight =
            new ConcurrentHashMap<>();

    // Executor for downstream work (virtual-thread-per-task).
    private final Executor downstreamExec = Executors.newVirtualThreadPerTaskExecutor();

    public DemoService(
            Bulkhead bulkhead,
            Stats stats,
            @Value("${poc.downstream.minDelayMs:150}") int minDelayMs,
            @Value("${poc.downstream.maxDelayMs:450}") int maxDelayMs,
            @Value("${poc.downstream.failureRate:0.05}") double failureRate
    ) {
        this.bulkhead = bulkhead;
        this.stats = stats;
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.failureRate = failureRate;
    }

    public Bulkhead bulkhead() {
        return bulkhead;
    }

    public Stats stats() {
        return stats;
    }

    public Map<String, CompletableFuture<Map<String, Object>>> inFlightSnapshot() {
        return Map.copyOf(inFlight);
    }

    public String submitOne() {
        String id = UUID.randomUUID().toString();

        CompletionStage<Map<String, Object>> stage = bulkhead.submit(() -> {
            // Proves “cold supplier”: only increments when admitted.
            stats.downstreamStarted.increment();

            CompletableFuture<Map<String, Object>> f = CompletableFuture.supplyAsync(() -> {
                sleepRandom();
                if (random.nextDouble() < failureRate) {
                    throw new RuntimeException("simulated downstream failure");
                }
                return Map.<String, Object>of(
                        "id", id,
                        "thread", Thread.currentThread().toString(),
                        "ok", true
                );
            }, downstreamExec);

            inFlight.put(id, f);

            // Cleanup registry when it completes one way or another
            f.whenComplete((v, e) -> inFlight.remove(id));

            return f;
        });

        // Normalize immediate rejection signal into registry-free outcome:
        stage.whenComplete((v, e) -> {
            if (e != null) {
                Throwable t = (e instanceof CompletionException ce) ? ce.getCause() : e;
                if (t instanceof BulkheadRejectedException) {
                    // rejected: supplier was not invoked; no inFlight entry
                }
            }
        });

        return id;
    }

    public boolean cancel(String id) {
        CompletableFuture<Map<String, Object>> f = inFlight.get(id);
        if (f == null) return false;

        // Note: cancelling returned stage releases capacity, but does NOT stop underlying work. :contentReference[oaicite:12]{index=12}
        return f.cancel(true);
    }

    private void sleepRandom() {
        int delay = minDelayMs + random.nextInt(Math.max(1, (maxDelayMs - minDelayMs)));
        try {
            Thread.sleep(Duration.ofMillis(delay));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            // Treat interrupt as “caller no longer cares” in this demo
            throw new CancellationException("interrupted");
        }
    }
}
