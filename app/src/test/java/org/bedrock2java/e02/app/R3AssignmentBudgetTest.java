package org.bedrock2java.e02.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

/** Projection conformance only: the report supplies the graph and all observations are complete. */
class R3AssignmentBudgetTest {
    private static final Version V = new Version(1, 0, 0);
    private static String id(int i) { return String.format(Locale.ROOT, "10000000-0000-4000-8000-%012d", i + 1); }
    private static String path(int i) { return String.format(Locale.ROOT, "p%02d/manifest.json", i); }
    private record Corpus(Report report, String log) {}

    private static Corpus corpus(boolean same) {
        var packs = new ArrayList<Pack>();
        var edges = new ArrayList<Edge>();
        var log = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            var needs = new ArrayList<Need>();
            int next = (i + 1) % 32;
            String source = path(i), name = same ? "EXTERNAL" : source + "/dependencies/1 @demo/api EXTERNAL";
            var module = new Component("data", id(i + 32), V);
            for (int j = 0; j < 64; j++) {
                boolean named = same || (j & 1) == 1;
                needs.add(same ? new Need("", null, "EXTERNAL", "EXTERNAL") : named
                        ? new Need("", null, "@demo/api", "1.0.0") : new Need(id(next), V, "", ""));
                edges.add(new Edge(source, j, named ? Resolution.EXTERNAL : Resolution.MATCH,
                        named ? List.of() : List.of(path(next))));
            }
            packs.add(new Pack(source, name, id(i), V, List.of(module), needs));
            log.append("Paquete ").append(name).append(' ').append(source).append(' ').append(id(i)).append(" 1.0.0\n");
            for (int k = 0; k < 64; k++) {
                int j = (i & 1) == 0 ? k : 63 - k;
                log.append("Dependencia de ").append(name).append(" · ").append(source).append("/dependencies/").append(j);
                if (same) log.append(" · módulo EXTERNAL · requisito EXTERNAL · EXTERNAL\n");
                else if ((j & 1) == 1) log.append(" · módulo @demo/api · requisito 1.0.0 · EXTERNAL\n");
                else log.append(" · UUID ").append(id(next)).append(" · versión requerida 1.0.0 · MATCH\n")
                        .append("  Candidato: ").append(path(next)).append(" 1.0.0\n");
            }
        }
        var inventory = new Inventory(SCHEMA, Layout.DIRECTORY, packs, List.of());
        return new Corpus(new Report(inventory, Status.COMPLETE, edges, List.of()), log.toString());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void assignsEveryCompleteDeclarationWithBoundedWork(boolean fourEqualValues) throws Exception {
        var c = corpus(fourEqualValues);
        var checks = new AtomicInteger();
        var deadline = InspectTime.start();
        long begin = System.nanoTime();
        new DependencyWitnesses(c.report(), () -> {
            checks.incrementAndGet();
            deadline.check();
        }).verify(c.log());
        assertEquals(2048, c.report().edges().size());
        assertTrue(checks.get() >= 2048 && checks.get() <= 750_000, () -> "checkpoints=" + checks);
        System.out.printf(Locale.ROOT, "R3 complete %s: 2048 declarations, %d characters, %d checkpoints, %d ms%n",
                fourEqualValues ? "four-equal" : "compound", c.log().length(), checks.get(), (System.nanoTime()-begin)/1_000_000L);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void interruptionAndExpiredDeadlinePropagate(boolean fourEqualValues) {
        var c = corpus(fourEqualValues);
        var polls = new AtomicInteger();
        var deadline = InspectTime.start();
        try {
            assertThrows(InterruptedException.class, () -> new DependencyWitnesses(c.report(), () -> {
                if (polls.incrementAndGet() == 4096) Thread.currentThread().interrupt();
                deadline.check();
            }).verify(c.log()));
            assertEquals(4096, polls.get());
        } finally { Thread.interrupted(); }
        var expired = new InspectTime(System.nanoTime() - 1L);
        var fault = assertThrows(Fault.class, () -> new DependencyWitnesses(c.report(), expired).verify(c.log()));
        assertEquals("LIMIT-001", fault.code());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void aStandaloneObservationRetainsOverlappingAlternativesForBothRowOrders(boolean reverse) throws Exception {
        var first = new Pack(path(0), "Azul", id(0), V, List.of(),
                List.of(new Need(id(1), V, "", ""), new Need("", null, "@demo/api", "1.0.0")));
        var target = new Pack(path(1), "Rojo", id(1), V, List.of(), List.of());
        var inv = new Inventory(SCHEMA, Layout.DIRECTORY, List.of(first, target), List.of());
        var report = new Report(inv, Status.COMPLETE, List.of(new Edge(path(0), 0, Resolution.MATCH, List.of(path(1))),
                new Edge(path(0), 1, Resolution.EXTERNAL, List.of())), List.of());
        // Both paths describe real declarations. In the unindexed row the short comparison to the
        // other declaration finishes first, but the longer observation belongs to the UUID.
        String compared = "En " + path(0) + " para 1.0.0, a diferencia de @demo/api (EXTERNAL), el UUID "
                + id(1) + " da MATCH.\n  Candidato: " + path(1) + " 1.0.0\n";
        String explicit = "En " + path(0) + "/dependencies/1: @demo/api, requisito 1.0.0, EXTERNAL.\n";
        new DependencyWitnesses(report, InspectTime.start()).verify(reverse ? explicit + compared : compared + explicit);
    }
}
