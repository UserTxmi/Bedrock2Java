package org.bedrock2java.e02.app;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.bedrock2java.inspect.Inspection.Fault;

/** One monotonic deadline for both ports, verification and publication. Providers must cooperate with interruption. */
record InspectTime(long deadline) {
    static InspectTime start() {
        return new InspectTime(System.nanoTime() + TimeUnit.SECONDS.toNanos(30));
    }

    void check() throws InterruptedException, Fault {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (deadline - System.nanoTime() <= 0) throw new Fault("LIMIT-001");
    }

    /** Only immutable values cross into this worker. Never leave a provider running after its command returns. */
    <T> T call(Callable<T> action) throws Fault, InterruptedException {
        check();
        var task = new FutureTask<>(action);
        Thread worker = Thread.ofVirtual().name("bedrock2java-inspect-port").start(task);
        try {
            T result = task.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            check();
            return result;
        } catch (TimeoutException expired) {
            throw new Fault("LIMIT-001");
        } catch (ExecutionException failed) {
            if (failed.getCause() instanceof InterruptedException cancel) throw cancel;
            if (failed.getCause() instanceof Fault fault) throw fault;
            throw new Fault("CONTRACT-001");
        } finally {
            task.cancel(true);
            boolean interrupted = false;
            while (worker.isAlive()) {
                try { worker.join(); }
                catch (InterruptedException stop) { interrupted = true; }
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
                throw new InterruptedException();
            }
        }
    }
}
