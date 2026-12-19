package org.bedrock2java.e01.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.bedrock2java.e01.Ports.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual report files, isolated injected ports; this suite does not claim a real Fabric build. */
final class ExactFindingsTest {
    private static final String COMPONENT = "/minecraft:item/components/minecraft:";
    private static final String ID = "/minecraft:item/description/identifier";
    private static final String JAR = "mod/synthetic.jar";
    private static final ObjectMapper JSON = new ObjectMapper();
    @TempDir Path tmp;

    private record Run(int exit, int calls, int published, Path reports) {}
    private static Finding finding(Plan p, String code, String property, Severity severity, Fidelity fidelity) {
        return new Finding(code, severity, p.item().id(), p.origin().itemSource(), property, fidelity,
                "Origen de prueba.", "Valor de prueba.", "Convertir.", "Revisar.");
    }
    private static List<Finding> exact(Plan p, boolean shortForm) {
        return new ArrayList<>(List.of(
                finding(p, "EXACT-ID", ID, Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-NAME", COMPONENT + (shortForm ? "display_name" : "display_name/value"),
                        Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-STACK", COMPONENT + "max_stack_size", Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-ICON", COMPONENT + (shortForm ? "icon" : "icon/textures/default"),
                        Severity.INFO, Fidelity.EXACT)));
    }
    private Run run(Analysis analysis, Mode mode) throws IOException {
        Path root = Files.createTempDirectory(tmp, "case");
        Path work = Files.createDirectory(root.resolve("work")), failure = Files.createDirectory(root.resolve("failure"));
        var calls = new AtomicInteger(); var publishes = new AtomicInteger();
        var session = new Boundaries.Session() {
            public Snapshot snapshot(long until) { return new Snapshot(Map.of()); }
            public Workspace workspace(boolean offline) { return new Workspace(work, root.resolve("cache"), offline); }
            public Path failureDirectory() { return failure; }
            public void publish() { publishes.incrementAndGet(); }
            public void close() {}
        };
        var app = new Conversion((in, out) -> session, (p, b, w, s) -> {}, Reports::write,
                new PrintStream(OutputStream.nullOutputStream()));
        var args = List.of("convert", "--input", "inputs", "--output", "out", "--mode",
                mode == Mode.STRICT ? "strict" : "permissive");
        int exit = app.run(args, (s,m) -> analysis, (p,w) -> {
            calls.incrementAndGet();
            return new Built(JAR, Map.of(JAR, "a".repeat(64)), Map.of(), 0);
        });
        return new Run(exit, calls.get(), publishes.get(), exit == 0 ? work : failure);
    }

    private static void checkReports(Run run, String status, List<Finding> expected) throws IOException {
        var json = JSON.readTree(Files.readAllBytes(run.reports().resolve("report.json")));
        String html = Files.readString(run.reports().resolve("report.html"));
        String log = Files.readString(run.reports().resolve("conversion.log"));
        assertEquals(status, json.path("status").asText()); assertEquals(expected.size(), json.path("findings").size());
        assertTrue(html.contains("Estado: " + status + " ")); assertTrue(log.contains("Estado: " + status + " "));
        for (int i = 0; i < expected.size(); i++) {
            var f = expected.get(i); var node = json.path("findings").get(i);
            var values = List.of(f.code(), f.severity().name(), f.item(), f.source(), f.property(), f.fidelity().name());
            int sectionStart = html.indexOf("<section><h3>" + f.code() + "</h3>");
            int blockStart = log.indexOf("Código: " + f.code() + "\n");
            assertTrue(sectionStart >= 0, f.code()); assertTrue(blockStart >= 0, f.code());
            String section = html.substring(sectionStart, html.indexOf("</section>", sectionStart));
            int next = log.indexOf("\nCódigo: ", blockStart);
            String block = log.substring(blockStart, next < 0 ? log.length() : next);
            var fields = List.of("code", "severity", "item", "source", "property", "fidelity");
            var labels = List.of("Código", "Gravedad", "Identificador", "Origen", "Propiedad", "Fidelidad");
            for (int n = 0; n < fields.size(); n++) {
                assertEquals(values.get(n), node.path(fields.get(n)).asText());
                String line = labels.get(n) + ": " + values.get(n);
                assertTrue(section.contains("<p>" + line + "</p>"), line);
                assertTrue(block.lines().anyMatch(line::equals), line);
            }
        }
    }
    @Test void strictSuccessPreservesExactTuplesInThreeReports() throws Exception {
        Plan p = Vectors.plan("ruby");
        for (boolean shortForm : List.of(true, false)) {
            var fs = exact(p, shortForm); var run = run(new Ready(p, fs), Mode.STRICT);
            assertEquals(0, run.exit()); assertEquals(1, run.calls()); assertEquals(1, run.published());
            checkReports(run, "SUCCESS", fs);
        }
    }
    @Test void projectionsRetainAnyValidPrecedingTracesWhenSuppliedByThePort() throws Exception {
        Plan p = Vectors.plan("lima");
        for (Mode mode : Mode.values()) {
            boolean strict = mode == Mode.STRICT;
            var fs = exact(p, false);
            fs.add(finding(p, "LOSS-001", COMPONENT + "glint", strict ? Severity.ERROR : Severity.WARNING,
                    strict ? Fidelity.UNSUPPORTED : Fidelity.PARTIAL));
            var run = run(strict ? new Rejected(fs) : new Ready(p, fs), mode);
            assertEquals(strict ? 2 : 0, run.exit()); assertEquals(strict ? 0 : 1, run.calls());
            assertEquals(strict ? 0 : 1, run.published()); checkReports(run, strict ? "REJECTED" : "PARTIAL", fs);
        }
    }
    @Test void rejectsInventedCodeWrongPointerSeverityAndFidelityBeforeBuild() throws Exception {
        Plan p = Vectors.plan("ruby");
        for (var invalid : List.of(finding(p, "FUTURE-999", ID, Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-COLOR", ID, Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-ID", COMPONENT + "max_stack_size", Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-ID", ID, Severity.WARNING, Fidelity.EXACT),
                finding(p, "EXACT-ID", ID, Severity.INFO, Fidelity.EQUIVALENT))) {
            var fs = exact(p, false); fs.set(0, invalid);
            var run = run(new Ready(p, fs), Mode.STRICT);
            assertEquals(1, run.exit()); assertEquals(0, run.calls()); assertEquals(0, run.published());
            var json = JSON.readTree(Files.readAllBytes(run.reports().resolve("report.json")));
            assertEquals("ANALYSIS-001", json.path("code").asText());
        }
    }
    @Test void swappedCodesDoNotSufficeEvenWhenAllFourPointersArePresent() throws Exception {
        Plan p = Vectors.plan("ruby"); var fs = exact(p, false);
        fs.set(0, finding(p, "EXACT-STACK", ID, Severity.INFO, Fidelity.EXACT));
        fs.set(2, finding(p, "EXACT-ID", COMPONENT + "max_stack_size", Severity.INFO, Fidelity.EXACT));
        var run = run(new Ready(p, fs), Mode.STRICT);
        assertEquals(1, run.exit()); assertEquals(0, run.calls()); assertEquals(0, run.published());
        assertEquals("ANALYSIS-001", JSON.readTree(Files.readAllBytes(run.reports().resolve("report.json")))
                .path("code").asText());
    }
    @Test void identifierAndDisplayNamePointersCannotBeInterchanged() throws Exception {
        Plan p = Vectors.plan("lima");
        var fs = exact(p, false);
        fs.set(0, finding(p, "EXACT-ID", COMPONENT + "display_name/value", Severity.INFO, Fidelity.EXACT));
        fs.set(1, finding(p, "EXACT-NAME", ID, Severity.INFO, Fidelity.EXACT));
        var run = run(new Ready(p, fs), Mode.STRICT);
        assertEquals(1, run.exit()); assertEquals(0, run.calls()); assertEquals(0, run.published());
        for (String name : List.of("report.json", "report.html", "conversion.log")) {
            String text = Files.readString(run.reports().resolve(name));
            assertTrue(text.contains("ANALYSIS-001"));
            assertFalse(text.contains("EXACT-ID")); assertFalse(text.contains("EXACT-NAME"));
        }
        // Even a direct sink call cannot promote a mislabeled exact trace.
        Reports.write(tmp, new RunReport("FAILED", Mode.STRICT, List.of(), fs.subList(0, 2),
                Map.of(), Map.of(), null, "ANALYSIS-001"));
        for (String name : List.of("report.json", "report.html", "conversion.log")) {
            String text = Files.readString(tmp.resolve(name));
            assertTrue(text.contains("IO-001"));
            assertFalse(text.contains("EXACT-ID")); assertFalse(text.contains("EXACT-NAME"));
        }
    }

    @Test void renderBoundaryPreservesTheFourLiteralCodesWithoutOrchestration() throws Exception {
        var fs = exact(Vectors.plan("ruby"), false);
        Reports.write(tmp, new RunReport("SUCCESS", Mode.STRICT, List.of(), fs, Map.of(), Map.of(), null, ""));
        checkReports(new Run(0, 0, 0, tmp), "SUCCESS", fs);
    }
    @Test void reportBoundaryDoesNotPromoteMalformedExactTuples() throws Exception {
        Plan p = Vectors.plan("ruby");
        var fs = List.of(finding(p, "FUTURE-999", ID, Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-COLOR", ID, Severity.INFO, Fidelity.EXACT),
                finding(p, "EXACT-ID", COMPONENT + "max_stack_size", Severity.INFO, Fidelity.EXACT));
        Reports.write(tmp, new RunReport("FAILED", Mode.STRICT, List.of(), fs, Map.of(), Map.of(), null, "ANALYSIS-001"));
        for (String name : List.of("report.json", "report.html", "conversion.log")) {
            String out = Files.readString(tmp.resolve(name));
            assertFalse(out.contains("FUTURE-999")); assertFalse(out.contains("EXACT-COLOR")); assertFalse(out.contains("EXACT-ID")); assertTrue(out.contains("IO-001"));
        }
    }
}
