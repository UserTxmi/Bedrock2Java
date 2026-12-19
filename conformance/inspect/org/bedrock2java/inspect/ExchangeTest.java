package org.bedrock2java.inspect;

import static org.bedrock2java.inspect.Inspection.*;
import static org.bedrock2java.inspect.Samples.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

class ExchangeTest {
    private static <T> T provider(Class<T> type) {
        var entries = ServiceLoader.load(type).stream().toList();
        assertEquals(1, entries.size(), type.getName());
        return entries.getFirst().get();
    }
    private void ab(View got, View expected) {
        assertEquals(expected, got);
    }
    private void bc(Inventory got, boolean solo) throws Exception {
        assertEquals(inventory(solo), got);
    }
    private void ca(Bundle bundle, boolean solo) throws Exception {
        var r = bundle.report();
        bc(r.inventory(), solo);
        assertEquals(edges(solo), r.edges());
        assertEquals(solo ? Status.ISSUES : Status.COMPLETE, r.status());
        assertEquals(solo ? 1 : 0, r.issues().size());
        if (solo) {
            var problem = r.issues().getFirst();
            assertEquals("DEP-MISSING", problem.code());
            assertEquals(B, problem.source());
            assertEquals(POINTER, problem.pointer());
            assertFalse(problem.detail().isBlank() || problem.remedy().isBlank());
            assertTrue(bundle.log().contains(problem.remedy()));
        }
        assertEquals(JSON.valueToTree(r), JSON.readTree(bundle.json()));
        assertEquals(OPEN + escape(bundle.log()) + CLOSE, bundle.html());
        for (var value : List.of(SCHEMA, "DIRECTORY", "Azul & Sur", B, BP, RP, "@minecraft/server", "EXTERNAL",
                r.status().name(), solo ? "DEP-MISSING" : "geometry.two", solo ? "MISSING" : "MATCH")) {
            assertTrue(bundle.log().contains(value), value);
        }
    }
    @Test void immutablePayloadAndKnownAnswers() throws Exception {
        var bytes = MODEL.data();
        var copy = new Payload(bytes);
        bytes[0] = 0;
        copy.data()[1] = 0;
        assertEquals(MODEL.size(), copy.size());
        assertEquals(MODEL, copy);
        ca(golden(false), false);
        ca(golden(true), true);
        assertTrue(golden(false).html().contains("Azul &amp; Sur"));
    }
    @Test void abMutation() {
        assertThrows(AssertionError.class, () -> ab(UNSAFE, SOLO));
    }
    @Test void nestedAndLooseExpectations() throws Exception {
        var nested = wrapped();
        assertEquals(3, nested.files().size());
        assertEquals(MODEL, nested.files().get("red.mcpack!/models/entity/double.geo.json"));
        assertEquals(List.of(BLUE_BYTES), List.copyOf(loose().files().values()));
        assertTrue(addon().length > 0);
        assertThrows(AssertionError.class, () -> ab(nested, FULL));
    }
    private View duplicate() {
        var files = new java.util.TreeMap<>(FULL.files());
        files.put("rose/manifest.json", RED_BYTES);
        return new View(SCHEMA, Layout.DIRECTORY, files);
    }
    private Inventory ambiguous() throws Exception {
        var packs = new java.util.ArrayList<>(inventory(false).packs());
        var files = new java.util.ArrayList<>(inventory(false).files());
        packs.add(new Pack("rose/manifest.json", RED.name(), RP, ONE, RED.modules(), RED.dependencies()));
        files.add(file("rose/manifest.json", RED_BYTES, Family.MANIFEST, List.of()));
        return new Inventory(SCHEMA, Layout.DIRECTORY, packs, files);
    }
    @Test void duplicateIsNotAnArbitraryWinner() throws Exception {
        var duplicate = duplicate();
        var expected = ambiguous();
        assertEquals(3, expected.packs().size());
        assertEquals(RED_BYTES, duplicate.files().get(expected.packs().getLast().manifest()));
        assertThrows(AssertionError.class, () -> bc(expected, false));
    }
    private View wrapped() {
        return new View(SCHEMA, Layout.MCADDON, Map.of("blue.mcpack!/manifest.json", BLUE_BYTES,
            "red.mcpack!/manifest.json", RED_BYTES, "red.mcpack!/models/entity/double.geo.json", MODEL));
    }
    private View loose() {
        return new View(SCHEMA, Layout.MCPACK, Map.of("manifest.json", BLUE_BYTES));
    }
    private byte[] addon() throws Exception {
        return zip(Map.of("blue.mcpack", new Payload(zip(loose().files())), "red.mcpack", new Payload(zip(Map.of(
            "manifest.json", RED_BYTES, "models/entity/double.geo.json", MODEL)))));
    }
    private Inventory moduleAsHeader() throws Exception {
        var original = inventory(false);
        var changed = new Pack(R, RED.name(), RES, ONE, RED.modules(), RED.dependencies());
        return new Inventory(SCHEMA, Layout.DIRECTORY, List.of(BLUE, changed), original.files());
    }
    @Test void bcMutation() {
        assertThrows(AssertionError.class, () -> bc(moduleAsHeader(), false));
    }
    private Bundle active(Bundle sample) {
        return new Bundle(sample.report(), sample.json(), sample.html() + "<script></script>", sample.log());
    }
    @Test void caMutation() throws Exception {
        var sample = golden(true);
        assertThrows(AssertionError.class, () -> ca(active(sample), true));
        assertThrows(AssertionError.class, () -> ca(new Bundle(sample.report(), golden(false).json(),
            sample.html(), sample.log()), true));
    }
    @Test @EnabledIfSystemProperty(named = "inspect.delivery", matches = "true")
    void delivery(@TempDir Path temp) throws Exception {
        switch (System.getProperty("inspect.owner")) {
            case "A" -> command(temp);
            case "B" -> reader();
            case "C" -> reporter();
            default -> fail("Unknown E02 scope");
        }
    }
    private void reader() throws Exception {
        var reader = provider(Reader.class);
        bc(reader.read(FULL), false);
        bc(reader.read(SOLO), true);
        assertEquals(ambiguous(), reader.read(duplicate()));
        assertEquals(List.of("blue.mcpack!/manifest.json", "red.mcpack!/manifest.json"),
            reader.read(wrapped()).packs().stream().map(Pack::manifest).toList());
        assertEquals("manifest.json", reader.read(loose()).packs().getFirst().manifest());
        assertEquals("PATH-001", assertThrows(Fault.class, () -> reader.read(UNSAFE)).code());
        var bad = new View(SCHEMA, Layout.MCPACK, Map.of("manifest.json", text("{\"a\":1,\"a\":2}")));
        assertEquals("JSON-001", assertThrows(Fault.class, () -> reader.read(bad)).code());
    }
    private void reporter() throws Exception {
        var reporter = provider(Reporter.class);
        ca(reporter.render(inventory(false)), false);
        ca(reporter.render(inventory(true)), true);
        assertEquals("CONTRACT-001", assertThrows(Fault.class, () -> reporter.render(moduleAsHeader())).code());
        var red = new Pack(R, RED.name(), RP, new Version(2, 0, 0), RED.modules(), RED.dependencies());
        var different = new Inventory(SCHEMA, Layout.DIRECTORY, List.of(BLUE, red), inventory(false).files());
        var r = reporter.render(different).report();
        assertEquals(Status.ISSUES, r.status());
        assertEquals(new Edge(B, 0, Resolution.VERSION, List.of(R)), r.edges().getFirst());
        assertEquals(List.of("DEP-VERSION"), r.issues().stream().map(Issue::code).toList());
        var duplicate = reporter.render(ambiguous()).report();
        assertEquals(new Edge(B, 0, Resolution.AMBIGUOUS, List.of(R, "rose/manifest.json")),
            duplicate.edges().getFirst());
        assertEquals(List.of("DEP-AMBIGUOUS", "PACK-DUPLICATE", "PACK-DUPLICATE"),
            duplicate.issues().stream().map(Issue::code).toList());
    }
    private static List<String> args(Path in, Path out) {
        return List.of("inspect", "--input", in.toString(), "--output", out.toString());
    }
    private void command(Path tmp) throws Exception {
        var app = provider(Command.class);
        for (boolean solo : List.of(false, true)) {
            var input = tmp.resolve("input" + solo);
            var view = solo ? SOLO : FULL;
            for (var e : view.files().entrySet()) {
                var file = input.resolve(e.getKey());
                Files.createDirectories(file.getParent());
                Files.write(file, e.getValue().data());
            }
            var inv = inventory(solo);
            var sample = golden(solo);
            Reader read = v -> { ab(v, view); return inv; };
            Reporter render = i -> { assertEquals(inv, i); return sample; };
            var out = tmp.resolve("out" + solo);
            assertEquals(solo ? 2 : 0, app.run(args(input, out), read, render));
            assertEquals(sample.json(), Files.readString(out.resolve("report.json")));
            assertEquals(sample.html(), Files.readString(out.resolve("report.html")));
            assertEquals(sample.log(), Files.readString(out.resolve("inspection.log")));
            var late = tmp.resolve("late" + solo);
            assertEquals(1, app.run(args(input, late), read, i -> active(sample)));
            assertFalse(Files.exists(late));
        }
        var dest = tmp.resolve("never");
        capture(app, dest, "case.zip", zip(FULL.files()), new View(SCHEMA, Layout.ZIP, FULL.files()));
        capture(app, dest, "case.mcpack", zip(loose().files()), loose());
        capture(app, dest, "case.mcaddon", addon(), wrapped());
        var unsafe = Files.write(tmp.resolve("bad.zip"), zip(UNSAFE.files()));
        assertEquals(2, app.run(args(unsafe, dest), v -> fail(), i -> fail()));
        assertFalse(Files.exists(dest));
    }
    private void capture(Command app, Path dest, String name, byte[] bytes, View expected) throws Exception {
        var archive = Files.write(dest.resolveSibling(name), bytes);
        var called = new java.util.concurrent.atomic.AtomicInteger();
        assertEquals(2, app.run(args(archive, dest), v -> {
            ab(v, expected); called.incrementAndGet(); throw new Fault("PACK-001");
        }, i -> fail()));
        assertEquals(1, called.get());
        assertFalse(Files.exists(dest));
    }
}
