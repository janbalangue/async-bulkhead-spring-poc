package io.janbalangue.poc;

import io.janbalangue.bulkhead.Bulkhead;
import io.janbalangue.bulkhead.BulkheadListener;
import io.janbalangue.bulkhead.TerminalKind;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BulkheadConfig {

    @Bean
    public Stats stats() {
        return new Stats();
    }

    @Bean
    public Bulkhead bulkhead(@Value("${poc.bulkhead.limit:8}") int limit, Stats stats) {
        BulkheadListener listener = new BulkheadListener() {
            @Override
            public void onAdmitted() {
                stats.admitted.increment();
            }

            @Override
            public void onRejected() {
                stats.rejected.increment();
            }

            @Override
            public void onReleased(TerminalKind kind, Throwable error) {
                switch (kind) {
                    case SUCCESS -> stats.releasedSuccess.increment();
                    case FAILURE -> stats.releasedFailure.increment();
                    case CANCELLED -> stats.releasedCancelled.increment();
                }
            }
        };

        // v0.3.x supports listener-based observability :contentReference[oaicite:8]{index=8}
        return new Bulkhead(limit, listener);
    }
}
