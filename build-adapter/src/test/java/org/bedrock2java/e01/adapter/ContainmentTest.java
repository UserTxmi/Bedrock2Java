package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.bedrock2java.e01.Ports.Workspace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;

@EnabledOnOs(OS.LINUX)
class ContainmentTest {
    @TempDir Path root;
    static Budget ten() { return new Budget(Duration.ofSeconds(10)); }
    static List<String> helper(String mode) throws Exception {
        String cp = Path.of(TrustedChild.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        return List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", cp,
                TrustedChild.class.getName(), mode);
    }
    @Test void cleanEnvironmentAndBoundedOutput() throws Exception {
        var ok = CapsuleProcess.run(helper("env"), root, ten(), 32);
        assertEquals(0, ok.exit()); assertEquals(5, ok.outputBytes());
        assertEquals("LIMIT-001", assertThrows(BuildStop.class,
                () -> CapsuleProcess.run(helper("output"), root, ten(), 1024)).code);
    }
    @Test void deadlineAndThreadCancellationAreNotSuccessfulBuilds() throws Exception {
        long before = System.nanoTime();
        assertEquals("LIMIT-001", assertThrows(BuildStop.class, () -> CapsuleProcess.run(
                List.of("/usr/bin/sleep", "30"), root, new Budget(Duration.ofMillis(150)), 32)).code);
        assertTrue(Duration.ofNanos(System.nanoTime() - before).toSeconds() < 5);
        var outcome = new AtomicReference<Throwable>();
        var worker = Thread.ofPlatform().start(() -> {
            try { CapsuleProcess.run(uncheckedHelper(), root, ten(), 32); }
            catch (Throwable e) { outcome.set(e); }
        });
        try {
            Path id = root.resolve("child.pid"); String pid = "";
            for (int i=0; i<200 && pid.isEmpty(); i++) {
                Thread.sleep(20);
                if (Files.exists(id)) pid = Files.readString(id);
            }
            assertFalse(pid.isEmpty());
            var child = ProcessHandle.of(Long.parseLong(pid)).orElseThrow();
            worker.interrupt(); worker.join(3000);
            assertFalse(worker.isAlive()); assertInstanceOf(InterruptedException.class, outcome.get());
            for (int i=0; i<100 && child.isAlive(); i++) Thread.sleep(10);
            assertFalse(child.isAlive(), "synthetic child should be reaped");
        } finally { worker.interrupt(); worker.join(3000); }
    }
    private static List<String> uncheckedHelper() throws Exception { return helper("family"); }
    @Test void cacheMissDoesNotLaunchOrModifyPreviousFiles() throws Exception {
        Path work = Files.createDirectory(root.resolve("work"), PrivatePaths.PRIVATE);
        Path cache = Files.createDirectory(root.resolve("cache"), PrivatePaths.PRIVATE);
        var ws = new Workspace(work, cache, true);
        PrivatePaths.validate(ws);
        assertEquals("CACHE-001", assertThrows(BuildStop.class, () ->
                IsolatedLoom.build(work.resolve("absent"), "b2j_probe", ws, root, ten())).code);
        try (var s = Files.list(cache)) { assertEquals(0,s.count()); }
        Path marker = Files.writeString(work.resolve("keep"), "untouched");
        assertEquals("OUTPUT-001", assertThrows(BuildStop.class, () -> PrivatePaths.validate(ws)).code);
        assertEquals("untouched", Files.readString(marker));
        assertEquals("PATH-001", assertThrows(BuildStop.class,
                () -> PrivatePaths.validate(new Workspace(work,work,true))).code);
    }
    @Test void offlineIsEnforcedBeyondTheGradleFlag() {
        var c = LinuxCapsule.base();
        assertTrue(c.containsAll(List.of("--unshare-all","--disable-userns","--die-with-parent","--clearenv")));
        assertFalse(c.contains("--share-net"));
        assertFalse(c.contains("/home")); assertFalse(c.contains("/etc")); assertFalse(c.contains("/"));
    }
}
