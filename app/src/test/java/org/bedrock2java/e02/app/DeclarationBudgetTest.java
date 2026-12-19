package org.bedrock2java.e02.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

/** Projection-only stress: 32 sources x 64 repeated named dependencies, no graph resolver. */
class DeclarationBudgetTest {
    private record Corpus(Report report, String log) {}
    private static Corpus corpus() {
        var packs = new ArrayList<Pack>();
        var edges = new ArrayList<Edge>();
        var log = new StringBuilder();
        var api = new Need("", null, "@demo/library", "1.0.0");
        var version = new Version(1, 0, 0);
        var component = new Component("data", "80000000-0000-4000-8000-000000000010", version);
        for (int n = 0; n < 32; n++) {
            String path = "p%02d/manifest.json".formatted(n);
            String id = "10000000-0000-4000-8000-%012d".formatted(n);
            packs.add(new Pack(path, "Paquete " + n, id, version, List.of(component),
                    Collections.nCopies(64, api)));
            for (int i = 0; i < 64; i++) {
                edges.add(new Edge(path, i, Resolution.EXTERNAL, List.of()));
                log.append("Petición en ").append(path);
                // Deliberately put unindexed witnesses first, then the indices they might have occupied.
                if (i >= 32) log.append("/dependencies/").append(i - 32);
                log.append(" de @demo/library 1.0.0: EXTERNAL.\n");
            }
        }
        var inv = new Inventory(SCHEMA, Layout.DIRECTORY, packs, List.of());
        return new Corpus(new Report(inv, Status.COMPLETE, edges, List.of()), log.toString());
    }

    @Test void boundedRepeatedClaimsCanBeReassignedWithoutRecursiveSearch() throws Exception {
        Corpus c = corpus();
        var polls = new AtomicInteger();
        var deadline = InspectTime.start();
        long start = System.nanoTime();
        var check = new DependencyWitnesses(c.report(), () -> { polls.incrementAndGet(); deadline.check(); });
        check.verify(c.log());
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(polls.get() >= 2048 && polls.get() < 500_000, () -> "checkpoint count: " + polls);
        System.out.printf("D150-R1 projection: 2048 declarations, %d chars, %d polls, %d ms%n",
                c.log().length(), polls.get(), ms);
    }

    @Test void explicitInterruptionDuringRepeatedValuesStopsAtTheNextCheckpoint() throws Exception {
        Corpus c = corpus();
        var calls = new AtomicInteger();
        var time = InspectTime.start();
        var check = new DependencyWitnesses(c.report(), () -> {
            if (calls.incrementAndGet() == 1024) Thread.currentThread().interrupt();
            time.check();
        });
        try {
            assertThrows(InterruptedException.class, () -> check.verify(c.log()));
            assertEquals(1024, calls.get());
        } finally { Thread.interrupted(); }
    }
}
