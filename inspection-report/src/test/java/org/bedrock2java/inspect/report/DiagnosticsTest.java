package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Synthetic inputs are typed, expected edges. Resolver and DTO validator are tested independently. */
class DiagnosticsTest {
    private static final Version ONE = new Version(1, 2, 3);
    private static final Version TWO = new Version(2, 0, 0);
    private static final String A = "10000000-0000-4000-8000-000000000001";
    private static final String B = "20000000-0000-4000-8000-000000000002";
    private static final String C = "30000000-0000-4000-8000-000000000003";
    private static final String D = "40000000-0000-4000-8000-000000000004";
    private static final String MODULE = "80000000-0000-4000-8000-000000000008";
    private static final String SHA = "0".repeat(64);

    private static Need need(String uuid) { return new Need(uuid, ONE, "", ""); }

    private static Pack pack(String root, String name, String uuid, Version version, Need... needs) {
        return new Pack(root + "/manifest.json", name, uuid, version, List.of(new Component("resources", MODULE, ONE)),
            List.of(needs));
    }

    private static Inventory inventory(Pack... packs) {
        var entries = List.of(packs).stream()
            .map(p -> new Entry(p.manifest(), 100, SHA, Family.MANIFEST, List.of())).toList();
        return new Inventory(SCHEMA, Layout.DIRECTORY, List.of(packs), entries);
    }

    private static Edge edge(Pack owner, int i, Resolution resolution, Pack... candidates) {
        return new Edge(owner.manifest(), i, resolution, List.of(candidates).stream().map(Pack::manifest).toList());
    }

    @Test void externalAndReciprocalMatchAreNotIssues() throws Exception {
        var a = pack("a", "Norte", A, ONE, need(B), new Need("", null, "@minecraft/server", "2.0.0-beta"));
        var b = pack("b", "Sur", B, ONE, need(A));
        var inv = inventory(a, b);
        var edges = List.of(edge(a, 0, Resolution.MATCH, b), edge(a, 1, Resolution.EXTERNAL), edge(b, 0, Resolution.MATCH, a));
        var r = Diagnostics.project(inv, edges, new Budget());
        assertSame(inv, r.inventory());
        assertEquals(edges, r.edges());
        assertEquals(Status.COMPLETE, r.status());
        assertEquals(List.of(), r.issues());
    }

    @Test void missingUsesOnlyKnownIdentityAndVersion() throws Exception {
        var a = pack("azul", "Azul", A, ONE, need(B));
        var report = Diagnostics.project(inventory(a), List.of(edge(a, 0, Resolution.MISSING)), new Budget());
        var issue = report.issues().getFirst();
        assertEquals(1, report.issues().size());
        assertEquals(Status.ISSUES, report.status());
        assertEquals("DEP-MISSING", issue.code());
        assertEquals(a.manifest(), issue.source());
        assertEquals("/dependencies/0", issue.pointer());
        assertTrue(issue.detail().contains("Azul"));
        assertTrue(issue.detail().contains(B));
        assertTrue(issue.detail().contains("1.2.3"));
        assertFalse(issue.remedy().isBlank());
    }

    @Test void versionDifferenceStillConnectsPacksAndShowsBothVersions() throws Exception {
        var a = pack("a", "Norte", A, ONE, need(B));
        var b = pack("b", "Sur", B, TWO);
        var r = Diagnostics.project(inventory(a, b), List.of(edge(a, 0, Resolution.VERSION, b)), new Budget());
        assertEquals(List.of("DEP-VERSION"), r.issues().stream().map(Issue::code).toList());
        assertTrue(r.issues().getFirst().detail().contains("1.2.3"));
        assertTrue(r.issues().getFirst().detail().contains("2.0.0"));
    }

    @Test void duplicatesAndSeparatedGroupsFollowEdgesAndKeepStableLocations() throws Exception {
        var a = pack("a", "Norte", A, ONE, need(D), need(B));
        var b = pack("b", "Sur", B, ONE);
        var c = pack("c", "Sur edición dos", B, TWO);
        var d = pack("d", "Isla", C, TWO);
        var edges = List.of(edge(a, 0, Resolution.MISSING), edge(a, 1, Resolution.AMBIGUOUS, b, c));
        var r = Diagnostics.project(inventory(a, b, c, d), edges, new Budget());
        assertEquals(List.of("DEP-MISSING", "DEP-AMBIGUOUS", "PACK-DUPLICATE", "PACK-DUPLICATE", "PACK-SEPARATE"),
            r.issues().stream().map(Issue::code).toList());
        assertEquals(List.of(a.manifest(), a.manifest(), b.manifest(), c.manifest(), d.manifest()),
            r.issues().stream().map(Issue::source).toList());
        assertEquals(List.of("/dependencies/0", "/dependencies/1", "/header/uuid", "/header/uuid", "/header/uuid"),
            r.issues().stream().map(Issue::pointer).toList());
        assertTrue(r.issues().get(1).detail().contains("2 manifiestos"));
        assertTrue(r.issues().get(4).detail().contains("2 grupos"));
        assertEquals(List.of(b.manifest(), c.manifest()), r.edges().get(1).candidates());
    }

    @Test void externalOnlyDoesNotConnectButDoesNotClaimModuleMissing() throws Exception {
        var api = new Need("", null, "@equipo/cosas", "beta");
        var a = pack("a", "Alfa", A, ONE, api);
        var b = pack("b", "Bravo", B, ONE, api);
        var c = pack("c", "Charlie", C, ONE, api);
        var edges = List.of(edge(a, 0, Resolution.EXTERNAL), edge(b, 0, Resolution.EXTERNAL), edge(c, 0, Resolution.EXTERNAL));
        var r = Diagnostics.project(inventory(a, b, c), edges, new Budget());
        assertEquals(List.of("PACK-SEPARATE"), r.issues().stream().map(Issue::code).toList());
        assertEquals(b.manifest(), r.issues().getFirst().source());
        assertTrue(r.issues().getFirst().detail().contains("3 grupos"));
    }

    @Test void maximumLegalNameDoesNotOverflowIssueOrLoseInput() throws Exception {
        var name = "🍋".repeat(159) + "<";
        var a = pack("a", name, A, ONE, need(B));
        var b = pack("b", "Sur", B, TWO);
        var r = Diagnostics.project(inventory(a, b), List.of(edge(a, 0, Resolution.VERSION, b)), new Budget());
        var i = r.issues().getFirst();
        assertTrue(i.detail().contains(name));
        for (String text : List.of(i.detail(), i.remedy())) {
            assertTrue(text.codePointCount(0, text.length()) <= 512);
            assertFalse(text.isBlank());
            assertEquals(1L, text.lines().count());
        }
    }

    @Test void countsOpaqueFilesAndAllObservationsIncludingDuplicates() throws Exception {
        var a = pack("a", "Alfa", A, ONE);
        var inv = new Inventory(SCHEMA, Layout.DIRECTORY, List.of(a), List.of(
            new Entry(a.manifest(), 10, SHA, Family.MANIFEST, List.of()),
            new Entry("a/models/doble.json", 40, SHA, Family.GEOMETRY, List.of(
                new Definition("geometry.id", "/minecraft:geometry/0/description/identifier"),
                new Definition("geometry.id", "/minecraft:geometry/1/description/identifier"))),
            new Entry("a/prueba.bin", 3, SHA, Family.OTHER, List.of())));
        var counts = Counts.of(inv, new Budget());
        assertEquals(2, counts.definitions());
        assertEquals(1, counts.files(Family.GEOMETRY));
        assertEquals(2, counts.definitions(Family.GEOMETRY));
        assertEquals(1, counts.files(Family.OTHER));
        assertEquals(0, counts.definitions(Family.OTHER));
        assertEquals(0, counts.files(Family.ITEM));
        assertEquals(Status.COMPLETE, Diagnostics.project(inv, List.of(), new Budget()).status());
    }

    @Test void projectionHonorsDeadlineAndInterruptWins() {
        var inv = inventory(pack("a", "Nombre", A, ONE));
        var ticks = new java.util.concurrent.atomic.AtomicLong();
        var budget = new Budget(ticks::get);
        ticks.set(30_000_000_000L);
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> Diagnostics.project(inv, List.of(), budget)).code());
        try {
            Thread.currentThread().interrupt();
            assertThrows(InterruptedException.class, () -> Diagnostics.project(inv, List.of(), budget));
            assertThrows(InterruptedException.class, () -> Counts.of(inv, budget));
        } finally {
            Thread.interrupted(); // Do not leak the test's interrupt to the test runner.
        }
    }
}
