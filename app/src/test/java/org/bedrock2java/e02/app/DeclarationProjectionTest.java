package org.bedrock2java.e02.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.bedrock2java.inspect.GoldenTools.*;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.LINUX)
@ResourceLock(Resources.SYSTEM_ERR)
class DeclarationProjectionTest {
    private static final String BLUE = "blue/manifest.json", RED = "red/manifest.json";
    private static final String OPEN = "<!doctype html><html lang=\"es\"><meta charset=\"utf-8\">"
            + "<title>Inspección Bedrock</title><body><pre>";
    private static final ObjectMapper JSON = new ObjectMapper();
    @TempDir Path root;

    private static Bundle human(Report r, String json, String log) {
        String html = OPEN + log.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                + "</pre></body></html>\n";
        return new Bundle(r, json, html, log);
    }

    private void command(View source, Bundle answer, int exit) throws Exception {
        Path in = root.resolve("input"), out = root.resolve("new");
        copy(source, in);
        var previous = Files.createDirectory(root.resolve("old"));
        Files.writeString(previous.resolve("keep.txt"), "Known previous result.\n");
        var before = R1CommandProbe.snapshot(root);
        var reads = new AtomicInteger();
        var reports = new AtomicInteger();
        var result = R1CommandProbe.run(in, out, seen -> {
            assertEquals(source, seen);
            reads.incrementAndGet();
            return answer.report().inventory();
        }, inv -> {
            assertEquals(answer.report().inventory(), inv);
            reports.incrementAndGet();
            return answer;
        });
        assertEquals(1, reads.get()); assertEquals(1, reports.get());
        assertEquals(exit, result.exit(), result.message());
        if (exit == 1) {
            assertTrue(result.message().startsWith("Bedrock2Java: CONTRACT-001."), result.message());
            assertEquals(before, R1CommandProbe.snapshot(root), "no residue, source/prior output unchanged");
        } else {
            R1CommandProbe.exact(out, answer);
            assertEquals("Known previous result.\n", Files.readString(previous.resolve("keep.txt")));
        }
    }

    @ParameterizedTest @ValueSource(strings = {"blue", "red", "solo"})
    void eachDeclarationRequiresItsOwnHumanEvidence(String choice) throws Exception {
        boolean solo = choice.equals("solo");
        var g = bundle(solo);
        String manifest = choice.equals("red") ? RED : BLUE;
        String original = dependencyLine(g.log(), manifest, 0);
        var log = g.log().replace(original + "\n", "");
        if (solo) assertTrue(log.contains("DEP-MISSING"));
        command(view(solo), human(g.report(), g.json(), log), 1);
    }

    private static String dependencyLine(String log, String manifest, int index) {
        return log.lines().filter(s -> s.startsWith("Dependencia " + manifest + "/dependencies/" + index + " "))
                .findFirst().orElseThrow();
    }

    @ParameterizedTest @ValueSource(strings = {"unindexed", "separate-candidate"})
    void labelsMayMoveAndCandidateMayBeShownOnAnotherLine(String style) throws Exception {
        var g = bundle(false);
        var need = g.report().inventory().packs().getFirst().dependencies().getFirst();
        String source = style.equals("unindexed") ? BLUE : BLUE + " · posición /dependencies/0";
        String wording = "En " + source + ", para " + need.uuid() + " a la versión 1.0.0: MATCH.\nCandidato: " + RED;
        String log = g.log().replace(dependencyLine(g.log(), BLUE, 0), wording);
        command(view(false), human(g.report(), g.json(), log), 0);
    }

    @ParameterizedTest @ValueSource(strings = {"two", "one", "same-index", "one-line"})
    void identicalDeclaredNeedsRequireTwoDistinctMentions(String style) throws Exception {
        var g = bundle(false);
        var inv = g.report().inventory();
        var blue = inv.packs().getFirst();
        var need = blue.dependencies().getFirst();
        var sourceFiles = new TreeMap<>(view(false).files());
        var node = JSON.readTree(sourceFiles.get(BLUE).data());
        var deps = (ArrayNode) node.get("dependencies");
        deps.insert(1, deps.get(0).deepCopy());
        byte[] bytes = JSON.writeValueAsBytes(node);
        sourceFiles.put(BLUE, new Payload(bytes));
        var entries = new ArrayList<>(inv.files());
        var old = entries.getFirst();
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        entries.set(0, new Entry(BLUE, bytes.length, sha, old.family(), old.definitions()));
        var packs = List.of(new Pack(BLUE, blue.name(), blue.uuid(), blue.version(), blue.modules(),
                List.of(need, need, blue.dependencies().getLast())), inv.packs().getLast());
        Inventory amended = new Inventory(SCHEMA, inv.layout(), packs, entries);
        var forward = g.report().edges().getFirst();
        var report = new Report(amended, Status.COMPLETE, List.of(forward,
                new Edge(BLUE, 1, Resolution.MATCH, forward.candidates()),
                new Edge(BLUE, 2, Resolution.EXTERNAL, List.of()), g.report().edges().getLast()), List.of());
        String first = "Desde " + BLUE + " se solicitó " + need.uuid() + " 1.0.0: MATCH.";
        String indexed = "Desde " + BLUE + " · posición /dependencies/0 se solicitó " + need.uuid() + " 1.0.0: MATCH.";
        String mentions = switch (style) {
            case "two" -> first + "\n" + indexed; // The first witness can be assigned to index 1.
            case "one" -> first;
            case "same-index" -> indexed + "\n" + indexed;
            case "one-line" -> first + " Otra declaración: " + indexed;
            default -> throw new AssertionError(style);
        };
        String log = g.log().replace(BLUE + "/dependencies/1", BLUE + "/dependencies/2")
                .replace(dependencyLine(g.log(), BLUE, 0), mentions + "\nCandidato de ambas: " + RED)
                .replace(old.bytes() + " " + old.sha256(), bytes.length + " " + sha);
        var answer = human(report, JSON.writeValueAsString(report) + "\n", log);
        command(new View(SCHEMA, inv.layout(), sourceFiles), answer,
                style.equals("one") || style.equals("same-index") ? 1 : 0);
    }
}
