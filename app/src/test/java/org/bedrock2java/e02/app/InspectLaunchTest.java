package org.bedrock2java.e02.app;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.bedrock2java.inspect.Inspection;
import org.junit.jupiter.api.Test;

class InspectLaunchTest {
    @Test void optionsAndPureServiceDispatch() {
        var args = List.of("inspect", "--output", "out dir", "--input", "in dir");
        var paths = InspectOptions.parse(args, true);
        assertEquals(Path.of("out dir").toAbsolutePath(), paths.output());
        assertEquals(Path.of("in dir").toAbsolutePath(), paths.input());
        assertEquals("--output", paths.absoluteArgs(true).get(1));
        assertThrows(IllegalArgumentException.class, () -> InspectOptions.parse(args, false));
        assertEquals(Inspection.Command.class, ServiceLoader.load(Inspection.Command.class)
                .stream().findFirst().orElseThrow().type().getInterfaces()[0]);
        assertEquals(1, InspectLauncher.dispatch(args)); // Real A, no B/C in this installation.
    }

    @Test void usageDoesNotResolveProviders() {
        for (var opts : List.of(List.of("inspect"), List.of("inspect", "--help"),
                List.of("inspect", "--input", "a", "--input", "b"),
                List.of("inspect", "--input", "a", "--output", ""),
                List.of("inspect", "--input", "@config", "--output", "b"),
                List.of("inspect", "--input", "a", "--mode", "b"),
                List.of("inspect", "--input", "a", "--output", "b", "--offline"))) {
            assertEquals(64, InspectLauncher.dispatch(opts));
        }
    }

    @Test void timeoutJoinsCooperatingPort() throws Exception {
        var done = new CountDownLatch(1);
        var time = new InspectTime(System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500));
        var error = assertThrows(Inspection.Fault.class, () -> time.call(() -> {
            try { new CountDownLatch(1).await(); return null; }
            finally { done.countDown(); }
        }));
        assertEquals("LIMIT-001", error.code());
        assertEquals(0, done.getCount(), "no worker outlives its call");
    }

    @Test void interruptPropagatesWithoutAnotherCall() throws Exception {
        var ready = new CountDownLatch(1);
        var done = new CountDownLatch(1);
        var signaled = new java.util.concurrent.atomic.AtomicBoolean();
        Thread owner = Thread.ofPlatform().start(() -> {
            try { InspectTime.start().call(() -> {
                try { ready.countDown(); new CountDownLatch(1).await(); return null; }
                finally { done.countDown(); }
            }); }
            catch (InterruptedException expected) { signaled.set(true); }
            catch (Inspection.Fault other) { throw new AssertionError(other); }
        });
        assertTrue(ready.await(3, TimeUnit.SECONDS));
        owner.interrupt(); owner.join(3000);
        assertFalse(owner.isAlive()); assertTrue(signaled.get()); assertEquals(0, done.getCount());
    }
}
