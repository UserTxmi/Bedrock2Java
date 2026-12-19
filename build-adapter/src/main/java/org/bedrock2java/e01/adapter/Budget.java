package org.bedrock2java.e01.adapter;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

final class Budget {
    private final long start = System.nanoTime();
    private final long nanos;

    Budget(Duration limit) { nanos = limit.toNanos(); }
    void check() throws BuildStop, InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException("Build cancelled");
        if (System.nanoTime() - start >= nanos) throw BuildStop.limit();
    }
    long remainingMillis() throws BuildStop, InterruptedException {
        check();
        return Math.max(1, TimeUnit.NANOSECONDS.toMillis(nanos - (System.nanoTime() - start)));
    }
}
