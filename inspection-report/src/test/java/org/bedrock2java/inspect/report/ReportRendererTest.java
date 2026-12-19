package org.bedrock2java.inspect.report;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.bedrock2java.inspect.ReportOracle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReportRendererTest {
    private static final JsonMapper JSON = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void commonReportIsRepresentedExactly(boolean solo) throws Exception {
        var source = ReportOracle.golden(solo).report();
        Bundle b = ReportRenderer.render(source, new Budget());
        assertSame(source, b.report());
        assertProjection(source, b);
        assertEquals(source, JSON.readValue(b.json(), Report.class));
        assertEquals(b, ReportRenderer.render(source, new Budget()));
        for (String value : List.of(b.json(), b.log(), b.html())) {
            assertFalse(value.startsWith("\ufeff"));
            assertTrue(value.endsWith("\n"));
            assertTrue(value.codePoints().noneMatch(c -> c != '\n' && Character.isISOControl(c)));
        }
        assertTrue(b.log().contains("inventario"));
        assertTrue(b.log().contains("no una conversión"));
        assertTrue(b.log().contains("OTHER (otros archivos)"));
        assertTrue(b.log().contains("GEOMETRY (geometrías): " + (solo ? "0 / 0" : "1 / 2")));
    }

    private static void assertProjection(Report r, Bundle b) throws Exception {
        assertEquals(JSON.valueToTree(r), JSON.readTree(b.json()));
        assertEquals(ReportOracle.html(b.log()), b.html());
        assertTrue(b.log().contains(r.status().name()));
        for (Edge edge : r.edges()) {
            assertTrue(b.log().contains(edge.manifest() + "/dependencies/" + edge.index()));
            assertTrue(b.log().contains(edge.resolution().name()));
            for (String candidate : edge.candidates()) assertTrue(b.log().contains(candidate));
        }
        for (Entry e : r.inventory().files()) {
            assertTrue(b.log().contains(e.path()));
            assertTrue(b.log().contains(e.sha256()));
            for (Definition d : e.definitions()) {
                assertTrue(b.log().contains(d.id()));
                assertTrue(b.log().contains(d.pointer()));
            }
        }
        for (Issue i : r.issues()) {
            assertTrue(b.log().contains(i.source() + i.pointer()));
            assertTrue(b.log().contains(i.code()));
            assertTrue(b.log().contains(i.detail()));
            assertTrue(b.log().contains(i.remedy()));
        }
    }

    @Test void specialLiteralsStayTextAndRoundTrip() throws Exception {
        var old = ReportOracle.golden(true).report();
        var p = old.inventory().packs().getFirst();
        String literal = "Lima & <etiqueta> \"fruta\" 🍋 &lt; \\literal";
        Pack changed = new Pack(p.manifest(), literal, p.uuid(), p.version(), p.modules(), p.dependencies());
        var changedInv = new Inventory(SCHEMA, Layout.DIRECTORY, List.of(changed), old.inventory().files());
        var source = new Report(changedInv, old.status(), old.edges(), old.issues());
        var b = ReportRenderer.render(source, new Budget());
        assertTrue(b.log().contains(literal));
        assertEquals(literal, JSON.readTree(b.json()).at("/inventory/packs/0/name").textValue());
        assertFalse(b.html().contains("<etiqueta>"));
        assertTrue(b.html().contains("Lima &amp; &lt;etiqueta&gt; \"fruta\" 🍋 &amp;lt; \\literal"));
        assertEquals(ReportOracle.html(b.log()), b.html());
    }

    @Test void oracleDetectsMixedMissingAndExtraContent() throws Exception {
        var b = ReportRenderer.render(ReportOracle.golden(true).report(), new Budget());
        var other = ReportRenderer.render(ReportOracle.golden(false).report(), new Budget());
        var r = b.report();
        assertThrows(AssertionError.class, () -> assertProjection(r, new Bundle(r, other.json(), b.html(), b.log())));
        assertThrows(AssertionError.class, () -> assertProjection(r, new Bundle(r, b.json(), b.html()+"extra", b.log())));
        String noTrace = b.log().replace("/dependencies/1", "/omitido");
        assertThrows(AssertionError.class, () ->
            assertProjection(r, new Bundle(r, b.json(), ReportOracle.html(noTrace), noTrace)));
        var wrong = new Report(r.inventory(), Status.COMPLETE, r.edges(), r.issues());
        assertThrows(AssertionError.class, () -> assertProjection(wrong, b));
    }

    @Test void timeBudgetAppliesDuringJsonWritesAndEscaping() throws Exception {
        var r = ReportOracle.golden(false).report();
        var ticks = new AtomicInteger();
        var budget = new Budget(() -> ticks.incrementAndGet() < 3 ? 0L : 30_000_000_000L);
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> ReportRenderer.render(r, budget)).code());
        var polls = new AtomicInteger();
        var busy = new Budget(() -> polls.incrementAndGet() < 5 ? 0L : 30_000_000_000L);
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> ReportRenderer.html("x".repeat(13000), busy)).code());
    }

    @Test void explicitInterruptionWins() throws Exception {
        var r = ReportOracle.golden(false).report();
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> ReportRenderer.render(r, new Budget()));
        } finally { Thread.interrupted(); }
    }

    @Test void limitIsPerEncodedFileNotJavaCharacters() throws Exception {
        String fixed = ReportOracle.html("");
        int room = MAX_REPORT - fixed.getBytes(UTF_8).length;
        String within = "🍋".repeat(room / 4) + "x".repeat(room % 4);
        assertEquals(MAX_REPORT, ReportRenderer.html(within, new Budget()).getBytes(UTF_8).length);
        assertEquals("LIMIT-001", assertThrows(Fault.class,
            () -> ReportRenderer.html(within + "x", new Budget())).code());
        // Text can fit on its own yet the required character references can exceed the HTML budget.
        String expands = "&".repeat(room / 5 + 1);
        assertEquals("LIMIT-001", assertThrows(Fault.class,
            () -> ReportRenderer.html(expands, new Budget())).code());
    }

    @Test void repeatedCandidatePathsCannotCreateAnOversizeJson() throws Exception {
        var old = ReportOracle.golden(false).report();
        var edges = new ArrayList<Edge>();
        var candidates = new ArrayList<String>();
        for (int i = 0; i < 32; i++) {
            candidates.add("a".repeat(60) + "/" + "b".repeat(60) + "/" + i + "/manifest.json");
        }
        for (int i = 0; i < 2048; i++) edges.add(new Edge(candidates.get(i / 64), i % 64, Resolution.AMBIGUOUS, candidates));
        // Independent serialization-boundary value: 32 candidate references for every declared edge.
        Report large = new Report(old.inventory(), Status.ISSUES, edges, old.issues());
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> ReportJson.encode(large, new Budget())).code());
    }
}
