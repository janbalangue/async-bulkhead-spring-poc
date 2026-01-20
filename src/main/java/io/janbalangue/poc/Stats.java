package io.janbalangue.poc;

import java.util.concurrent.atomic.LongAdder;

public final class Stats {
    public final LongAdder admitted = new LongAdder();
    public final LongAdder rejected = new LongAdder();

    public final LongAdder releasedSuccess = new LongAdder();
    public final LongAdder releasedFailure = new LongAdder();
    public final LongAdder releasedCancelled = new LongAdder();

    public final LongAdder downstreamStarted = new LongAdder(); // proves “cold supplier”
}
