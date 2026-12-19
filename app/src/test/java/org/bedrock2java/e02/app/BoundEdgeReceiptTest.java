package org.bedrock2java.e02.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import static org.bedrock2java.inspect.GoldenTools.*;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

/** Typed data-only Reporter fixtures. A checks shape and order, not the graph algorithm in C. */
@EnabledOnOs(OS.LINUX)
@ResourceLock(Resources.SYSTEM_ERR)
class BoundEdgeReceiptTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BLUE = "blue/manifest.json", RED = "red/manifest.json";
    private static final String OPEN = "<!doctype html><html lang=\"es\"><meta charset=\"utf-8\">"
            + "<title>Inspección Bedrock</title><body><pre>";
    @TempDir Path root;

    private static Issue dep(Edge e) {
        return new Issue("DEP-" + e.resolution(), e.manifest(), "/dependencies/" + e.index(),
                "La dependencia requiere atención.", "Revisá el paquete indicado.");
    }
    private static List<Issue> dependencies(List<Edge> edges) {
        return edges.stream().filter(e -> switch (e.resolution()) {
            case VERSION, MISSING, AMBIGUOUS -> true;
            default -> false;
        }).map(BoundEdgeReceiptTest::dep).toList();
    }
    private static String v(Version x) { return x.major() + "." + x.minor() + "." + x.patch(); }

    // All three projections describe the SAME fixture, even when the model itself is inconsistent.
    private static Bundle render(Inventory inv, List<Edge> edges, List<Issue> issues) throws Exception {
        Status status = issues.isEmpty() ? Status.COMPLETE : Status.ISSUES;
        var r = new Report(inv, status, edges, issues);
        var log = new StringBuilder("Inspección Bedrock · inspect/v1 · " + inv.layout() + " · " + status
                + "\nInventario, no conversión.\n");
        for (var i : issues) log.append("%s %s%s %s %s%n".formatted(
                i.code(), i.source(), i.pointer(), i.detail(), i.remedy()));
        int at = 0;
        for (var p : inv.packs()) {
            log.append("Paquete %s %s %s %s%n".formatted(p.name(), p.uuid(), v(p.version()), p.manifest()));
            for (var c : p.modules()) log.append("Módulo %s %s %s%n".formatted(c.type(), c.uuid(), v(c.version())));
            for (int n = 0; n < p.dependencies().size(); n++) {
                var need = p.dependencies().get(n);
                var e = edges.get(at++);
                var selector = need.version() == null ? need.module() : need.uuid();
                var version = need.version() == null ? need.requirement() : v(need.version());
                log.append("Declaración %s/dependencies/%d %s %s %s%n".formatted(
                        p.manifest(), n, selector, version, e.resolution()));
                for (var path : e.candidates()) log.append("Candidato: ").append(path).append('\n');
            }
        }
        var familyCounts = new LinkedHashMap<Family, int[]>();
        for (var f : inv.files()) {
            var counts = familyCounts.computeIfAbsent(f.family(), k -> new int[2]);
            counts[0]++; counts[1] += f.definitions().size();
            log.append("Archivo %s %s %s %s%n".formatted(f.path(), f.family(), f.bytes(), f.sha256()));
            for (var d : f.definitions()) log.append("Definición %s %s%n".formatted(d.id(), d.pointer()));
        }
        int total = inv.files().stream().mapToInt(f -> f.definitions().size()).sum();
        log.append("Paquetes: %d, archivos: %d, definiciones: %d%n".formatted(inv.packs().size(), inv.files().size(), total));
        familyCounts.forEach((f, c) -> log.append("%s %s/%s%n".formatted(f, c[0], c[1])));
        String s = log.toString();
        return new Bundle(r, JSON.writeValueAsString(r) + "\n",
                OPEN + s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</pre></body></html>\n", s);
    }

    private void run(View view, Bundle answer, int rc) throws Exception {
        Path input = root.resolve("input"), output = root.resolve("result");
        copy(view, input);
        Files.writeString(Files.createDirectory(root.resolve("previous")).resolve("preserved"), "old result");
        var original = R1CommandProbe.snapshot(root);
        var reads = new AtomicInteger();
        var renders = new AtomicInteger();
        var result = R1CommandProbe.run(input, output, shown -> {
            reads.incrementAndGet(); assertEquals(view, shown); return answer.report().inventory();
        }, inv -> { renders.incrementAndGet(); assertEquals(answer.report().inventory(), inv); return answer; });
        assertEquals(1, reads.get()); assertEquals(1, renders.get());
        assertEquals(rc, result.exit(), result.message());
        if (rc == 1) {
            assertTrue(result.message().startsWith("Bedrock2Java: CONTRACT-001."), result.message());
            assertEquals(original, R1CommandProbe.snapshot(root), "no publication, residue or input/previous change");
        } else {
            R1CommandProbe.exact(output, answer);
        }
    }

    static Stream<Arguments> badShapes() {
        return Stream.of(
            Arguments.of(0, Resolution.MATCH, 0), Arguments.of(0, Resolution.MATCH, 2),
            Arguments.of(0, Resolution.VERSION, 0), Arguments.of(0, Resolution.VERSION, 2),
            Arguments.of(0, Resolution.AMBIGUOUS, 0), Arguments.of(0, Resolution.AMBIGUOUS, 1),
            Arguments.of(0, Resolution.MISSING, 1), Arguments.of(1, Resolution.EXTERNAL, 1),
            Arguments.of(0, Resolution.EXTERNAL, 0), Arguments.of(1, Resolution.MATCH, 1),
            Arguments.of(1, Resolution.VERSION, 1), Arguments.of(1, Resolution.MISSING, 0),
            Arguments.of(1, Resolution.AMBIGUOUS, 2));
    }

    @ParameterizedTest(name = "dependency {0}, resolution {1}, candidate count {2}") @MethodSource("badShapes")
    void incompatibleCardinalityOrSelector(int index, Resolution resolution, int n) throws Exception {
        var gold = bundle(false);
        var edges = new ArrayList<>(gold.report().edges());
        List<String> names = switch (n) { case 0 -> List.of(); case 1 -> List.of(RED); default -> List.of(BLUE, RED); };
        edges.set(index, new Edge(BLUE, index, resolution, names));
        var changed = render(gold.report().inventory(), edges, dependencies(edges));
        if (index == 0 && resolution == Resolution.MATCH && n == 0)
            changed = new Bundle(changed.report(), changed.json(), gold.html(), gold.log());
        run(view(false), changed, 1);
    }

    static Stream<String> badIssues() {
        return Stream.of("absent", "duplicate", "wrong-code", "wrong-source", "wrong-index", "extra-MATCH",
                "extra-EXTERNAL", "out-of-order", "nbsp-only-remedy", "nbsp-only-detail", "package-before-dependency");
    }
    @ParameterizedTest @MethodSource("badIssues")
    void dependencyIssueSequence(String condition) throws Exception {
        var gold = bundle(false);
        var inv = gold.report().inventory();
        var edges = new ArrayList<>(gold.report().edges());
        edges.set(0, new Edge(BLUE, 0, Resolution.MISSING, List.of()));
        var first = dep(edges.getFirst());
        var other = new Issue("DEP-MISSING", RED, "/dependencies/0", first.detail(), first.remedy());
        List<Issue> issues = switch (condition) {
            case "absent" -> List.of();
            case "duplicate" -> List.of(first, first);
            case "wrong-code" -> List.of(new Issue("DEP-VERSION", BLUE, first.pointer(), first.detail(), first.remedy()));
            case "wrong-source" -> List.of(other);
            case "wrong-index" -> List.of(new Issue(first.code(), BLUE, "/dependencies/1", first.detail(), first.remedy()));
            case "extra-MATCH" -> List.of(first, other);
            case "extra-EXTERNAL" -> List.of(first, new Issue(first.code(), BLUE, "/dependencies/1", first.detail(), first.remedy()));
            case "out-of-order" -> {
                edges.set(2, new Edge(RED, 0, Resolution.VERSION, List.of(BLUE)));
                yield List.of(dep(edges.get(2)), first);
            }
            case "nbsp-only-remedy" -> List.of(new Issue(first.code(), BLUE, first.pointer(), first.detail(), "\u00a0"));
            case "nbsp-only-detail" -> List.of(new Issue(first.code(), BLUE, first.pointer(), "\u00a0", first.remedy()));
            case "package-before-dependency" -> List.of(new Issue("PACK-SEPARATE", RED, "/header/uuid",
                    "Paquete separado.", "Revisá los grupos."), first);
            default -> throw new IllegalArgumentException(condition);
        };
        run(view(false), render(inv, edges, issues), 1);
    }
    @Test void fullGolden() throws Exception { run(view(false), bundle(false), 0); }
    @Test void soloGolden() throws Exception { run(view(true), bundle(true), 2); }

    @Test void acceptsAmbiguousDependencyAndOrderedDuplicatePackageIssues() throws Exception {
        // The common duplicate case: rose has the SAME manifest bytes as red.
        var v = view(false);
        var files = new java.util.TreeMap<>(v.files());
        String rose = "rose/manifest.json";
        files.put(rose, files.get(RED));
        var declared = inventory(false);
        var packs = new ArrayList<>(declared.packs());
        var red = packs.getLast();
        packs.add(new Pack(rose, red.name(), red.uuid(), red.version(), red.modules(), red.dependencies()));
        var entries = new ArrayList<>(declared.files());
        var redFile = entries.stream().filter(f -> RED.equals(f.path())).findFirst().orElseThrow();
        entries.add(new Entry(rose, redFile.bytes(), redFile.sha256(), Family.MANIFEST, List.of()));
        var inv = new Inventory(SCHEMA, Layout.DIRECTORY, packs, entries);
        var edges = new ArrayList<>(bundle(false).report().edges());
        edges.set(0, new Edge(BLUE, 0, Resolution.AMBIGUOUS, List.of(RED, rose)));
        edges.add(new Edge(rose, 0, Resolution.MATCH, List.of(BLUE)));
        var issues = new ArrayList<>(dependencies(edges));
        for (var manifest : List.of(RED, rose)) issues.add(new Issue("PACK-DUPLICATE", manifest, "/header/uuid",
                "UUID de cabecera repetido.", "Revisá las cabeceras."));
        run(new View(SCHEMA, Layout.DIRECTORY, files), render(inv, edges, issues), 2);
    }
    private static Entry manifestEntry(String path, Payload content) throws Exception {
        var sha = java.security.MessageDigest.getInstance("SHA-256").digest(content.data());
        return new Entry(path, content.size(), java.util.HexFormat.of().formatHex(sha), Family.MANIFEST, List.of());
    }

    @Test void nonmatchingVersionStillHasOneCandidateAndItsIssue() throws Exception {
        var v = view(false);
        var existing = inventory(false);
        var documents = new java.util.TreeMap<>(v.files());
        var rootNode = (com.fasterxml.jackson.databind.node.ObjectNode) JSON.readTree(documents.get(RED).data());
        ((com.fasterxml.jackson.databind.node.ObjectNode) rootNode.get("header"))
                .set("version", JSON.valueToTree(List.of(2, 0, 0)));
        var newRed = new Payload(JSON.writeValueAsBytes(rootNode));
        documents.put(RED, newRed);
        var oldRed = existing.packs().getLast();
        var red = new Pack(RED, oldRed.name(), oldRed.uuid(), new Version(2, 0, 0),
                oldRed.modules(), oldRed.dependencies());
        var entries = new ArrayList<>(existing.files());
        entries.set(1, manifestEntry(RED, newRed));
        var inv = new Inventory(SCHEMA, Layout.DIRECTORY, List.of(existing.packs().getFirst(), red), entries);
        var edges = new ArrayList<>(bundle(false).report().edges());
        edges.set(0, new Edge(BLUE, 0, Resolution.VERSION, List.of(RED)));
        run(new View(SCHEMA, Layout.DIRECTORY, documents), render(inv, edges, dependencies(edges)), 2);
    }

    @Test void acceptsASeparatePackageAndPreservesNonblankUnicodeProse() throws Exception {
        String path = "white/manifest.json";
        String id = "50000000-0000-4000-8000-000000000005", component = "60000000-0000-4000-8000-000000000006";
        var data = new Payload(("""
            {"format_version":2,"header":{"name":"Blanco","description":"Grupo separado","uuid":"%s",
            "version":[1,0,0],"min_engine_version":[1,20,60]},"modules":[{"type":"data","uuid":"%s",
            "version":[1,0,0]}]}
            """).formatted(id, component).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var documents = new java.util.TreeMap<>(view(false).files());
        documents.put(path, data);
        var existing = inventory(false);
        var packs = new ArrayList<>(existing.packs());
        var v = new Version(1, 0, 0);
        packs.add(new Pack(path, "Blanco", id, v, List.of(new Component("data", component, v)), List.of()));
        var entries = new ArrayList<>(existing.files());
        entries.add(manifestEntry(path, data));
        var inv = new Inventory(SCHEMA, Layout.DIRECTORY, packs, entries);
        var issue = new Issue("PACK-SEPARATE", path, "/header/uuid", "Este grupo está separado.",
                "\u00a0Revisá sus dependencias.");
        run(new View(SCHEMA, Layout.DIRECTORY, documents),
                render(inv, bundle(false).report().edges(), List.of(issue)), 2);
    }

}
