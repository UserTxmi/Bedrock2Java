package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ServiceLoader;
import org.bedrock2java.inspect.ReportOracle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Mutates only the two human views returned by the installed reporter; never manufactures an edge. */
class DeclarationMutationTest {
    private static Bundle live(Inventory in) throws Exception {
        var providers = ServiceLoader.load(Reporter.class).stream().toList();
        assertEquals(1, providers.size());
        var bundle = providers.getFirst().get().render(in);
        assertSame(in, bundle.report().inventory());
        ReportRendererTest.assertProjection(bundle.report(), bundle);
        return bundle;
    }

    private static Inventory fixture(boolean solo) throws Exception {
        return ReportOracle.golden(solo).report().inventory();
    }

    private static String trace(Edge edge) {
        return edge.manifest() + "/dependencies/" + edge.index();
    }

    private static ArrayList<String> lines(Bundle b) { return new ArrayList<>(b.log().lines().toList()); }

    /** Identify just the implementation's declaration line, not an issue with the exact same trace. */
    private static int row(List<String> lines, Edge edge) {
        var positions = java.util.stream.IntStream.range(0, lines.size())
            .filter(i -> lines.get(i).startsWith("Dependencia de ")
                && lines.get(i).contains(" · " + trace(edge) + " · ")).boxed().toList();
        assertEquals(1, positions.size(), trace(edge));
        return positions.getFirst();
    }

    private static void reject(Bundle old, List<String> lines) {
        String log = String.join("\n", lines) + "\n";
        assertNotEquals(old.log(), log);
        var altered = new Bundle(old.report(), old.json(), ReportOracle.html(log), log);
        assertSame(old.report(), altered.report());
        assertSame(old.json(), altered.json());
        assertNotEquals(old.html(), altered.html());
        assertThrows(AssertionError.class, () -> ReportRendererTest.assertProjection(old.report(), altered));
    }

    @Test void soloMissingDeclarationMustSurviveBesideItsUnchangedIssue() throws Exception {
        Bundle solo = live(fixture(true));
        Edge missing = solo.report().edges().getFirst();
        assertEquals(Resolution.MISSING, missing.resolution());
        var lines = lines(solo);
        String removed = lines.remove(row(lines, missing));
        assertTrue(removed.contains(" · MISSING "));
        assertEquals(solo.log().lines().count() - 1, lines.size());
        var issue = solo.report().issues().getFirst();
        assertEquals("DEP-MISSING", issue.code());
        assertTrue(lines.stream().anyMatch(line -> line.contains(issue.code())
            && line.contains(trace(missing)) && line.contains(issue.detail()) && line.contains(issue.remedy())));
        reject(solo, lines);
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2})
    void eachFullDeclarationHasItsOwnWitness(int position) throws Exception {
        Bundle full = live(fixture(false));
        assertEquals(List.of(Resolution.MATCH, Resolution.EXTERNAL, Resolution.MATCH),
            full.report().edges().stream().map(Edge::resolution).toList());
        var lines = lines(full);
        lines.remove(row(lines, full.report().edges().get(position)));
        reject(full, lines);
    }

    @Test void identicalNeedsStillHaveDifferentDeclarationIndices() throws Exception {
        Inventory original = fixture(false);
        Pack p = original.packs().getFirst();
        Need same = new Need("", null, "@minecraft/common", "1.2.3");
        var needs = new ArrayList<>(p.dependencies());
        needs.add(same); needs.add(same);
        var packs = new ArrayList<>(original.packs());
        packs.set(0, new Pack(p.manifest(), p.name(), p.uuid(), p.version(), p.modules(), needs));
        Bundle b = live(new Inventory(original.schema(), original.layout(), packs, original.files()));
        var first = b.report().edges().get(2);
        var second = b.report().edges().get(3);
        assertEquals(first.manifest(), second.manifest());
        assertEquals(2, first.index()); assertEquals(3, second.index());
        var lines = lines(b);
        int one = row(lines, first), two = row(lines, second);
        assertEquals(lines.get(one).replace(trace(first), trace(second)), lines.get(two));
        lines.remove(two);
        reject(b, lines);
        var duplicateTrace = lines(b);
        duplicateTrace.set(two, duplicateTrace.get(one));  // unchanged count, same selector elsewhere
        reject(b, duplicateTrace);
    }

    @Test void candidateBelongsToItsDeclaringEdgeNotToTheInventoryAtLarge() throws Exception {
        Bundle b = live(fixture(false));
        var lines = lines(b);
        var edges = b.report().edges();
        int forward = row(lines, edges.getFirst()) + 1, reverse = row(lines, edges.getLast()) + 1;
        assertTrue(lines.get(forward).startsWith("  Candidato: " + edges.getFirst().candidates().getFirst() + " · "));
        assertTrue(lines.get(reverse).startsWith("  Candidato: " + edges.getLast().candidates().getFirst() + " · "));
        Collections.swap(lines, forward, reverse);
        reject(b, lines); // every candidate still appears exactly once in a candidate row
        lines = lines(b);
        lines.remove(forward);
        reject(b, lines); // candidate path still appears in file, pack and opposite declaration
    }

    @ParameterizedTest @ValueSource(ints = {0, 1})
    void selectorAloneCannotChangeInBothHumanViews(int position) throws Exception {
        Bundle b = live(fixture(false));
        var edge = b.report().edges().get(position);
        var need = b.report().inventory().packs().getFirst().dependencies().get(edge.index());
        String target = need.version() == null ? need.module() : need.uuid();
        String replacement = need.version() == null ? "@minecraft/other" : b.report().inventory().packs().getFirst().uuid();
        var lines = lines(b);
        int at = row(lines, edge);
        lines.set(at, lines.get(at).replace(target, replacement));
        reject(b, lines);
    }

    @Test void versionAndResolutionCannotBeBorrowedFromElsewhere() throws Exception {
        Bundle b = live(fixture(false));
        var e = b.report().edges().getFirst();
        var lines = lines(b);
        int at = row(lines, e);
        lines.set(at, lines.get(at).replace("1.0.0", "1.0.01"));
        reject(b, lines);
        lines = lines(b);
        lines.set(at, lines.get(at).replace(" · MATCH ", " · MATCHED "));
        reject(b, lines);
    }
}
