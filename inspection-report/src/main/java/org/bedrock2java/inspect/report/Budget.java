package org.bedrock2java.inspect.report;

import java.util.function.LongSupplier;
import org.bedrock2java.inspect.Inspection.Fault;

/** One monotonic budget for all three in-memory phases of one render request. */
final class Budget {
    private final LongSupplier nanos;
    private final long start;
    private static final long LIMIT = 30_000_000_000L;

    Budget() { this(System::nanoTime); }

    Budget(LongSupplier clock) {
        nanos = clock;
        start = nanos.getAsLong();
    }

    void check() throws Fault, InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (nanos.getAsLong() - start >= LIMIT) throw new Fault("LIMIT-001");
    }
}
