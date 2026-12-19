package org.bedrock2java.e01.app;

import static org.bedrock2java.e01.Ports.*;
import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.app.testing.ControlAnalyzer;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class CacheGuidanceR2Test {
    @TempDir Path root;

    @ParameterizedTest @ValueSource(booleans = {true, false})
    void failureBeforeASessionKeepsTheExplicitModeOnTheConsole(boolean offline) {
        var stream = new ByteArrayOutputStream();
        var app = new Conversion((in,out) -> { throw new Boundaries.Failure("CACHE-001"); },
                (p,b,w,s) -> fail("No receipt"), (dir,r) -> fail("No session"),
                new PrintStream(stream, true, StandardCharsets.UTF_8));
        var args = new ArrayList<>(List.of("convert", "--input", "input", "--output", "new"));
        if (offline) args.add("--offline");
        int exit = app.run(args, (s,m) -> fail("No analysis"), (p,w) -> fail("No build"));
        assertEquals(1, exit);
        assertTrue(stream.toString(StandardCharsets.UTF_8).contains("CACHE-001. " +
                (offline ? "Con --offline" : "Sin --offline")));
    }

    @ParameterizedTest @ValueSource(booleans = {true, false})
    void onlyTheRequestedModeSelectsTheCacheGuidance(boolean offline) throws Exception {
        var guides = new ArrayList<String>();
        var snapshot = Vectors.input("lima");
        for (String prose : List.of("Offline cache miss.", "Network available. Please reconnect.")) {
            Path dir = Files.createTempDirectory(root, "case-");
            var stream = new ByteArrayOutputStream();
            var calls = new AtomicInteger();
            var session = new Boundaries.Session() {
                public Snapshot snapshot(long deadline) { return snapshot; }
                public Workspace workspace(boolean requested) {
                    assertEquals(offline, requested);
                    return new Workspace(dir.resolve("build"), dir.resolve("cache"), requested);
                }
                public Path failureDirectory() { return dir; }
                public void publish() { fail("CACHE-001 must not publish"); }
                public void close() {}
            };
            var application = new Conversion((in,out) -> session, (p,b,w,s) -> fail("No receipt"),
                    Reports::write, new PrintStream(stream, true, StandardCharsets.UTF_8));
            var args = new ArrayList<>(List.of("convert", "--input", "input", "--output", "new"));
            if (offline) args.add("--offline");
            int exit = application.run(args, new ControlAnalyzer(), (plan,workspace) -> {
                calls.incrementAndGet();
                return new Failed("CACHE-001", prose, prose, false);
            });
            assertEquals(1, exit); assertEquals(1, calls.get());
            var json = Receipts.JSON.readTree(Files.readAllBytes(dir.resolve("report.json")));
            assertEquals("CACHE-001", json.path("code").asText());
            assertEquals(offline, json.required("offline").booleanValue());
            String advice = json.required("guidance").textValue();
            assertTrue(advice.startsWith(offline ? "Con --offline" : "Sin --offline"));
            assertTrue(advice.contains("caché privada") && advice.contains("verific"));
            assertFalse(advice.contains(prose)); // Provider details remain data, never the selector.
            guides.add(advice);
            for (String text : List.of(Files.readString(dir.resolve("report.html")),
                    Files.readString(dir.resolve("conversion.log")), stream.toString(StandardCharsets.UTF_8))) {
                assertTrue(text.contains("CACHE-001") && text.contains(advice));
            }
        }
        assertEquals(guides.get(0), guides.get(1));
    }
}
