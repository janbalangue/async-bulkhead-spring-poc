package io.janbalangue.poc;

import io.janbalangue.bulkhead.Bulkhead;
import io.janbalangue.bulkhead.BulkheadRejectedException;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DemoServiceTest {

    @Test
    void submitOne_whenAdmitted_invokesColdSupplier_incrementsDownstreamStarted_andCleansUpRegistry() throws Exception {
        Bulkhead bulkhead = mock(Bulkhead.class);
        Stats stats = new Stats();

        // Admit: invoke the supplier and return its stage
        when(bulkhead.submit(any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Supplier<CompletionStage<Map<String, Object>>> supplier =
                    (Supplier<CompletionStage<Map<String, Object>>>) inv.getArgument(0);
            return supplier.get();
        });

        DemoService svc = new DemoService(bulkhead, stats, 1, 2, 0.0);

        String id = svc.submitOne();
        assertNotNull(id);

        // "cold supplier" proof: only increments if admitted and supplier invoked
        assertEquals(1L, stats.downstreamStarted.sum(), "downstreamStarted should increment only on admission");

        // Wait briefly until the async work completes and registry cleans up
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        boolean cleared = false;
        while (System.nanoTime() < deadline) {
            if (!svc.inFlightSnapshot().containsKey(id)) {
                cleared = true;
                break;
            }
            Thread.sleep(10);
        }
        assertTrue(cleared, "inFlight registry should remove the id after completion");
    }

    @Test
    void submitOne_whenRejected_doesNotInvokeSupplier_andDoesNotIncrementDownstreamStarted() {
        Bulkhead bulkhead = mock(Bulkhead.class);
        Stats stats = new Stats();

        // Avoid needing a real constructor: use a mock throwable instance
        BulkheadRejectedException bre = mock(BulkheadRejectedException.class);
        when(bulkhead.submit(any())).thenThrow(bre);

        DemoService svc = new DemoService(bulkhead, stats, 1, 2, 0.0);

        assertThrows(BulkheadRejectedException.class, svc::submitOne);
        assertEquals(0L, stats.downstreamStarted.sum(), "should remain 0 when rejected (supplier not invoked)");
        assertTrue(svc.inFlightSnapshot().isEmpty(), "no registry entry should be created on rejection");
    }

    @Test
    void cancel_whenIdNotPresent_returnsFalse() {
        Bulkhead bulkhead = mock(Bulkhead.class);
        Stats stats = new Stats();

        DemoService svc = new DemoService(bulkhead, stats, 1, 2, 0.0);

        assertFalse(svc.cancel("missing-id"));
    }

    @Test
    void cancel_whenPresent_returnsTrueAndCancelsFuture() throws InterruptedException {
        Bulkhead bulkhead = mock(Bulkhead.class);
        Stats stats = new Stats();

        // Admit but return a never-completing future so we can cancel deterministically.
        when(bulkhead.submit(any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Supplier<CompletionStage<Map<String, Object>>> supplier =
                    (Supplier<CompletionStage<Map<String, Object>>>) inv.getArgument(0);

            // Temporarily swap: we want supplier invoked (to prove admission), but we also want to control the future.
            // We'll let supplier run, but it will store its future in the registry; we then cancel it.
            return supplier.get();
        });

        DemoService svc = new DemoService(bulkhead, stats, 1, 2, 0.0);

        String id = svc.submitOne();

        CompletableFuture<Map<String, Object>> f = svc.inFlightSnapshot().get(id);
        assertNotNull(f, "future should be registered on admission");

        boolean cancelled = svc.cancel(id);
        assertTrue(cancelled, "cancel should be issued");

        // The registry cleanup happens via whenComplete; cancellation should eventually remove it.
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        boolean cleared = false;
        while (System.nanoTime() < deadline) {
            if (!svc.inFlightSnapshot().containsKey(id)) {
                cleared = true;
                break;
            }
            Thread.sleep(10);
        }
        assertTrue(cleared, "inFlight registry should remove the id after cancellation");
    }
}

