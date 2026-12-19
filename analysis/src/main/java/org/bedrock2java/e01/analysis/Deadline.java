package org.bedrock2java.e01.analysis;

import java.util.function.LongSupplier;
import org.bedrock2java.e01.bedrock.InputCause;
import org.bedrock2java.e01.bedrock.InputProblem;

/** Cooperative budget with bounded parse/decode stages; monotonic, no process/thread creation. */
final class Deadline {
    private static final long BUDGET = 30_000_000_000L;
    private final LongSupplier clock;
    private final long start;
    Deadline(LongSupplier clock) { this.clock=clock; this.start=clock.getAsLong(); }
    void check() throws InputProblem {
        if (clock.getAsLong()-start >= BUDGET || Thread.currentThread().isInterrupted()) {
            throw new InputProblem("LIMIT-001","","","",InputCause.DEADLINE);
        }
    }
}
