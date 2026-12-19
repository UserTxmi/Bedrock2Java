package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Runs a fixed constructor's argument vector (never a shell), drains but does not expose tool output. */
final class CapsuleProcess {
    record Outcome(int exit, long outputBytes) {}
    private CapsuleProcess() {}

    static Outcome run(List<String> command, Path cwd, Budget budget, long maxBytes)
            throws IOException, InterruptedException {
        budget.check();
        var pb = new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true);
        pb.environment().clear();
        pb.environment().put("LANG", "C");
        Process p = pb.start();
        AtomicLong bytes = new AtomicLong();
        AtomicBoolean ioError = new AtomicBoolean();
        Thread drain = Thread.ofVirtual().unstarted(() -> {
            try (var stream = p.getInputStream()) {
                byte[] buffer = new byte[4096];
                for (int n; (n = stream.read(buffer)) != -1;) {
                    if (bytes.addAndGet(n) > maxBytes) { terminate(p); break; }
                }
            } catch (IOException e) { ioError.set(true); }
        });
        try {
            p.getOutputStream().close();
            drain.start();
            while (!p.waitFor(Math.min(100, budget.remainingMillis()), TimeUnit.MILLISECONDS)) budget.check();
            drain.join(Math.min(1000, budget.remainingMillis()));
            if (bytes.get() > maxBytes || drain.isAlive()) throw BuildStop.limit();
            if (ioError.get()) throw BuildStop.build();
            return new Outcome(p.exitValue(), bytes.get());
        } finally {
            terminate(p);
            // PID-namespace init and --die-with-parent are the actual tree boundary, not this snapshot.
            boolean reinterrupt = false;
            long cleanupEnd = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (p.isAlive() && System.nanoTime() < cleanupEnd) {
                try { p.waitFor(100, TimeUnit.MILLISECONDS); }
                catch (InterruptedException e) { reinterrupt = true; }
            }
            p.getInputStream().close();
            if (reinterrupt) Thread.currentThread().interrupt();
            if (p.isAlive()) throw BuildStop.host();
        }
    }

    private static void terminate(Process p) {
        if (p.isAlive()) {
            var processes = p.descendants().toList();
            p.destroyForcibly();
            for (var child : processes) if (child.isAlive()) child.destroyForcibly();
        }
    }
}
