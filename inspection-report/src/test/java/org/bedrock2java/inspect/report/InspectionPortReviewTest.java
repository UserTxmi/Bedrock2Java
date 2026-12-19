package org.bedrock2java.inspect.report;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ServiceLoader;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bedrock2java.inspect.ReportOracle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Independent boundary review: typed source data, no input files, no sibling providers. */
class InspectionPortReviewTest {
    private static final String HEADER = "10000000-0000-4000-8000-000000000001";
    private static final String MODULE = "20000000-0000-4000-8000-000000000002";
    private static final Version ONE = new Version(1, 0, 0);
    private static final String LITERAL = "Lima <etiqueta> &amp; </pre> \"🍋\"";
    private static final JsonMapper JSON = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    private static Inventory cohort(int size, String name, int perPack) {
        var files = new ArrayList<Entry>();
        var packs = new ArrayList<Pack>();
        var needs = Collections.nCopies(perPack, new Need(HEADER, ONE, "", ""));
        for (int i = 0; i < size; i++) {
            String path = String.format(Locale.ROOT, "p%02d/manifest.json", i);
            packs.add(new Pack(path, name + i, HEADER, new Version(i + 1, 0, 0),
                List.of(new Component("data", MODULE, ONE)), needs));
            files.add(new Entry(path, 1024, "a".repeat(64), Family.MANIFEST, List.of()));
        }
        return new Inventory(SCHEMA, Layout.DIRECTORY, packs, files);
    }

    private static void concordance(Bundle b) throws Exception {
        assertEquals(JSON.valueToTree(b.report()), JSON.readTree(b.json()));
        assertEquals(ReportOracle.html(b.log()), b.html());
        for (Pack pack : b.report().inventory().packs()) {
            assertTrue(b.log().contains(pack.name()));
            assertTrue(b.log().contains(pack.manifest()));
            assertTrue(b.log().contains(pack.uuid()));
            assertTrue(b.log().contains(pack.version().major() + ".0.0"));
        }
        for (Issue issue : b.report().issues()) {
            assertTrue(b.log().contains(issue.source() + issue.pointer()));
            assertTrue(b.log().contains(issue.detail()));
            assertTrue(b.log().contains(issue.remedy()));
        }
    }

    private static Reporter reporter() {
        var ports = ServiceLoader.load(Reporter.class).stream().toList();
        assertEquals(1, ports.size());
        return ports.getFirst().get();
    }

    @Test void interruptionWhileWritingJsonIsNotConvertedIntoAReceiptOrPlainFault() {
        Inventory inv = cohort(16, "Revisión", 64);
        var fixture = new Report(inv, Status.COMPLETE, List.of(), List.of());
        // Typed serialization probe only. It is intentionally not a graph-resolution receipt.
        var polls = new AtomicInteger();
        var budget = new Budget(() -> {
            if (polls.incrementAndGet() == 3) Thread.currentThread().interrupt();
            return 0L;
        });
        try {
            assertThrows(InterruptedException.class, () -> ReportJson.encode(fixture, budget));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test @EnabledIfSystemProperty(named = "inspect.delivery", matches = "true")
    void exactStaticEnvelopeCandidateIdentitiesAndConcurrentCallsOnTheInstalledPort() throws Exception {
        Reporter port = reporter();
        var inv = cohort(2, LITERAL, 1);
        Bundle b = port.render(inv);
        assertEquals(inv, b.report().inventory());
        assertEquals(Status.ISSUES, b.report().status());
        var paths = inv.packs().stream().map(Pack::manifest).toList();
        assertEquals(List.of(new Edge(paths.get(0), 0, Resolution.AMBIGUOUS, paths),
            new Edge(paths.get(1), 0, Resolution.AMBIGUOUS, paths)), b.report().edges());
        assertEquals(List.of("DEP-AMBIGUOUS", "DEP-AMBIGUOUS", "PACK-DUPLICATE", "PACK-DUPLICATE"),
            b.report().issues().stream().map(Issue::code).toList());
        concordance(b);
        assertFalse(b.html().contains("<etiqueta>"));
        assertTrue(b.html().contains("&lt;etiqueta&gt; &amp;amp; &lt;/pre&gt;"));
        assertTrue(b.log().contains(LITERAL));
        // Changing one view or deleting one trace even from both text views must falsify the oracle.
        String changedJson = b.json().replaceFirst("AMBIGUOUS", "MATCH");
        assertThrows(AssertionError.class, () -> concordance(new Bundle(b.report(), changedJson, b.html(), b.log())));
        String deleted = b.log().replace(b.report().issues().getFirst().detail(), "[omitido]");
        assertThrows(AssertionError.class, () -> concordance(new Bundle(b.report(), b.json(),
            ReportOracle.html(deleted), deleted)));
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var jobs = new ArrayList<java.util.concurrent.Future<Bundle>>();
            for (int n = 0; n < 2; n++) jobs.add(pool.submit(() -> {
                gate.await(10, TimeUnit.SECONDS);
                return port.render(inv);
            }));
            for (var job : jobs) assertEquals(b, job.get(10, TimeUnit.SECONDS));
        }
    }

    @Test @EnabledIfSystemProperty(named = "inspect.delivery", matches = "true")
    void htmlExpansionAloneCanRejectAnOtherwiseInRangeInventoryOnTheInstalledPort() throws Exception {
        Reporter port = reporter();
        // All 16 duplicate headers must remain candidates for all 1,024 declared dependencies.
        Bundle neutral = port.render(cohort(16, "~".repeat(140), 64));
        long occurrences = neutral.log().chars().filter(c -> c == '~').count();
        assertTrue(occurrences >= 16L * 64 * 16 * 140);
        for (String out : List.of(neutral.json(), neutral.log(), neutral.html())) {
            assertTrue(out.getBytes(UTF_8).length < MAX_REPORT);
        }
        assertTrue(neutral.html().getBytes(UTF_8).length + 4L * occurrences > MAX_REPORT);
        // Single-byte '&' has the same width in the log/JSON but becomes '&amp;' in the HTML.
        var expanding = cohort(16, "&".repeat(140), 64);
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> port.render(expanding)).code());
    }
}
