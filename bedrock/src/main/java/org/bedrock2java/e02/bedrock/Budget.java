package org.bedrock2java.e02.bedrock;

import java.util.function.LongSupplier;
import org.bedrock2java.inspect.Inspection.Fault;

/** Per-reader cooperative limits; never reset counters between files or containers. */
public final class Budget {
    private final LongSupplier nanoTime;
    private final long start;
    private int tokens;
    private int definitions;

    public Budget() { this(System::nanoTime); }
    Budget(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
        this.start = nanoTime.getAsLong();
    }

    public void check() throws Fault, InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (nanoTime.getAsLong() - start >= 30_000_000_000L) throw new Fault("LIMIT-001");
    }

    public void tokens(int count) throws Fault, InterruptedException {
        check();
        tokens = add(tokens, count, 1_048_576);
    }

    public void definitions(int count) throws Fault, InterruptedException {
        check();
        definitions = add(definitions, count, 4096);
    }

    private static int add(int used, int increment, int ceiling) throws Fault {
        if (increment < 0 || increment > ceiling - used) throw new Fault("LIMIT-001");
        return used + increment;
    }
}
