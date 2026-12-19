package org.bedrock2java.e01;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.bedrock2java.e01.Ports.*;

class BoundaryTest {
    @Test void goldenPairsAndNegative() throws Exception {
        for (var line : Files.readAllLines(Vectors.ROOT.resolve("vectors/SHA256SUMS"))) {
            var parts = line.split("  ", 2);
            var bytes = Files.readAllBytes(Vectors.ROOT.resolve(parts[1]));
            var sha256 = MessageDigest.getInstance("SHA-256").digest(bytes);
            assertEquals(parts[0], HexFormat.of().formatHex(sha256), parts[1]);
        }
        for (var key : List.of("ruby", "azure", "lima")) {
            var plan = Vectors.plan(key);
            var files = Vectors.input(key).files();
            assertEquals(5, files.size());
            assertTrue(files.containsKey(plan.origin().itemSource()));
            assertEquals(1, plan.schema());
            assertEquals("b2j_" + plan.pack().toString().replace("-", ""), plan.modId());
            assertEquals(plan.png(), files.get(plan.origin().iconSource()));
            var hash = MessageDigest.getInstance("SHA-256").digest(plan.png().data());
            assertEquals(plan.pngSha256(), HexFormat.of().formatHex(hash));
        }
        assertFalse(Vectors.input("missing").files().containsKey("RP/textures/items/missing.png"));
    }

    @Test void independentPorts() throws Exception {
        var plan = Vectors.plan("lima");
        Analyzer analyzer = (snapshot, mode) -> new Ready(plan, List.of());
        Backend backend = (value, workspace) -> new Failed("CACHE-001", "cold", "prefetch", false);
        var ready = assertInstanceOf(Ready.class, analyzer.analyze(Vectors.input("lima"), Mode.STRICT));
        var result = backend.build(ready.plan(), new Workspace(Path.of("tmp"), Path.of("cache"), true));
        assertEquals("CACHE-001", assertInstanceOf(Failed.class, result).code());
    }

    private static <T> T provider(Class<T> type) {
        var providers = ServiceLoader.load(type).stream().toList();
        assertEquals(1, providers.size(), type.getName());
        return providers.getFirst().get();
    }

    @Test @EnabledIfSystemProperty(named = "e01.delivery", matches = "true")
    @EnabledIfSystemProperty(named = "e01.module", matches = "app|analysis|build-adapter")
    void delivery(@TempDir Path temp) throws Exception {
        switch (System.getProperty("e01.module")) {
            case "app" -> checkApp(temp);
            case "analysis" -> checkAnalyzer();
            case "build-adapter" -> checkBackend(temp);
            default -> fail("Unknown module");
        }
    }

    private void checkApp(Path temp) throws Exception {
        var calls = new AtomicInteger();
        var expected = Vectors.input("missing");
        Analyzer reject = (input, mode) -> {
            assertEquals(expected, input);
            assertEquals(Mode.STRICT, mode);
            calls.incrementAndGet();
            return new Rejected(List.of(new Finding("TEXTURE-001", Severity.ERROR, "b2j_test:missing",
                    "RP/textures/items/missing.png", "minecraft:icon", Fidelity.INVALID,
                    "absent", "no icon", "reject", "restore PNG")));
        };
        var output = temp.resolve("out");
        var args = List.of("convert", "--input", Vectors.ROOT.resolve("examples/missing").toString(),
                "--output", output.toString(), "--mode", "strict");
        int exit = provider(Application.class).run(args, reject, (plan, ws) -> fail("Built a rejection"));
        assertEquals(2, exit);
        assertEquals(1, calls.get());
        assertFalse(Files.exists(output));
    }

    private void checkAnalyzer() throws Exception {
        var analyzer = provider(Analyzer.class);
        for (var key : List.of("ruby", "azure", "lima")) {
            var result = analyzer.analyze(Vectors.input(key), Mode.STRICT);
            assertEquals(Vectors.plan(key), assertInstanceOf(Ready.class, result).plan());
        }
        for (var mode : Mode.values()) {
            var result = analyzer.analyze(Vectors.input("missing"), mode);
            var rejected = assertInstanceOf(Rejected.class, result);
            assertTrue(rejected.findings().stream().anyMatch(f -> f.code().equals("TEXTURE-001")
                    && f.source().equals("RP/textures/items/missing.png") && f.item().equals("b2j_test:missing")));
        }
    }

    private void checkBackend(Path temp) throws Exception {
        var plan = Vectors.plan("lima");
        var bad = new Plan(1, plan.pack(), plan.modId(), plan.item(), plan.origin(), plan.png(), "0".repeat(64));
        var work = new Workspace(Files.createDirectory(temp.resolve("work")),
                Files.createDirectory(temp.resolve("cache")), true);
        var result = provider(Backend.class).build(bad, work);
        var failed = assertInstanceOf(Failed.class, result);
        assertEquals("PLAN-001", failed.code());
        assertFalse(failed.generated());
        for (var dir : List.of(work.root(), work.cache())) {
            try (var files = Files.list(dir)) { assertEquals(0, files.count()); }
        }
    }
}
