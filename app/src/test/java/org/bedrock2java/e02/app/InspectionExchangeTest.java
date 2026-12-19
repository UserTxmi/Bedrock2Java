package org.bedrock2java.e02.app;

import static org.bedrock2java.inspect.GoldenTools.*;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/** Exercise the actual command, capture and publication with immutable test-only producer receipts. */
@EnabledOnOs(OS.LINUX)
class InspectionExchangeTest {
    @TempDir Path root;
    private Path input, output;
    private List<String> args;

    private void setup() throws Exception {
        input = root.resolve("source");
        output = root.resolve("private-output");
        copy(view(false), input);
        args = List.of("inspect", "--output", output.toString(), "--input", input.toString());
    }
    private void noPublication() throws Exception {
        assertFalse(Files.exists(output));
        try (var entries = Files.list(root)) { assertEquals(List.of(input), entries.toList()); }
        for (var e : view(false).files().entrySet())
            assertArrayEquals(e.getValue().data(), Files.readAllBytes(input.resolve(e.getKey())));
    }
    private static Inventory first(Inventory i, String path, int length, String digest) {
        var entries = new ArrayList<>(i.files());
        var f = entries.getFirst();
        entries.set(0, new Entry(path, length, digest, f.family(), f.definitions()));
        return new Inventory(i.schema(), i.layout(), i.packs(), entries);
    }

    @Test void invalidReceiptStopsBeforeReporter() throws Exception {
        setup();
        var good = inventory(false);
        var f = good.files().getFirst();
        var invalid = List.<UnaryOperator<Inventory>>of(i -> null,
                i -> new Inventory("old", i.layout(), i.packs(), i.files()),
                i -> new Inventory(i.schema(), Layout.ZIP, i.packs(), i.files()),
                i -> new Inventory(i.schema(), i.layout(), i.packs(), i.files().subList(1, i.files().size())),
                i -> first(i, "data/manifest.json", f.bytes(), f.sha256()),
                i -> first(i, f.path(), f.bytes() - 1, f.sha256()),
                i -> first(i, f.path(), f.bytes(), "0".repeat(64)));
        for (var mutation : invalid) {
            var calls = new AtomicInteger();
            var renders = new AtomicInteger();
            assertEquals(1, new InspectCommand().run(args, v -> {
                assertEquals(view(false), v);
                calls.incrementAndGet(); return mutation.apply(good);
            }, i -> { renders.incrementAndGet(); return null; }));
            assertEquals(1, calls.get());
            assertEquals(0, renders.get());
            noPublication();
        }
    }

    @Test void contentAndOperationalFailuresDoNotPublish() throws Exception {
        setup();
        var good = inventory(false);
        for (var code : List.of("PACK-001", "JSON-001", "LIMIT-001")) {
            assertEquals(2, new InspectCommand().run(args, v -> { throw new Fault(code); }, i -> fail()));
            noPublication();
        }
        assertEquals(1, new InspectCommand().run(args, v -> good, i -> { throw new Fault("unrecognized"); }));
        noPublication();
        assertEquals(1, new InspectCommand().run(args, v -> good, i -> { throw new AssertionError("test detail"); }));
        noPublication();
        assertEquals(1, new InspectCommand().run(args, v -> good, i -> null));
        noPublication();
    }

    @Test void interruptedReporterCannotPublish() throws Exception {
        setup();
        var inv = inventory(false);
        var reached = new CountDownLatch(1);
        var finished = new CountDownLatch(1);
        var code = new AtomicInteger();
        var owner = Thread.ofPlatform().start(() -> code.set(new InspectCommand().run(args, v -> inv, i -> {
            try { reached.countDown(); new CountDownLatch(1).await(); return null; }
            finally { finished.countDown(); }
        })));
        assertTrue(reached.await(5, TimeUnit.SECONDS));
        owner.interrupt(); owner.join(5000);
        assertFalse(owner.isAlive());
        assertEquals(0, finished.getCount()); assertEquals(130, code.get());
        noPublication();
    }

    @Test void twoCommandsThatReachedRenderCannotReplaceEachOther() throws Exception {
        setup();
        var inv = inventory(false);
        var answer = bundle(false);
        var ready = new CountDownLatch(2);
        var go = new CountDownLatch(1);
        Reporter reporter = i -> {
            ready.countDown();
            if (!go.await(5, TimeUnit.SECONDS)) throw new AssertionError("barrier");
            return answer;
        };
        var a = new AtomicInteger();
        var b = new AtomicInteger();
        Thread one = Thread.ofPlatform().start(() -> a.set(new InspectCommand().run(args, v -> inv, reporter)));
        Thread two = Thread.ofPlatform().start(() -> b.set(new InspectCommand().run(args, v -> inv, reporter)));
        try { assertTrue(ready.await(5, TimeUnit.SECONDS)); }
        finally { go.countDown(); one.join(6000); two.join(6000); }
        assertFalse(one.isAlive() || two.isAlive());
        assertEquals(List.of(0, 1), java.util.stream.Stream.of(a.get(), b.get()).sorted().toList());
        assertEquals(answer.html(), Files.readString(output.resolve("report.html")));
        assertEquals(answer.json(), Files.readString(output.resolve("report.json")));
        assertEquals(answer.log(), Files.readString(output.resolve("inspection.log")));
        try (var children = Files.list(output)) { assertEquals(3, children.count()); }
        var forbidden = new AtomicInteger();
        assertEquals(1, new InspectCommand().run(args, v -> { forbidden.incrementAndGet(); return inv; },
                i -> { forbidden.incrementAndGet(); return answer; }));
        assertEquals(0, forbidden.get());
        assertEquals(answer.log(), Files.readString(output.resolve("inspection.log")));
    }
}
