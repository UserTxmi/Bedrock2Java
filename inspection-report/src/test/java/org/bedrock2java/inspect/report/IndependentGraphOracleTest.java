package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Non-author regression: a small exhaustive candidate scan and transitive closure, not a second provider. */
@EnabledIfSystemProperty(named = "inspect.delivery", matches = "true")
class IndependentGraphOracleTest {
    private static String uuid(int i) { return String.format(Locale.ROOT, "00000000-0000-4000-8000-%012x", i + 1); }
    private static Version v(int major) { return new Version(major, 2, 3); }
    private record Location(String code, String source, String pointer) {}

    @Test void candidateScanAndTransitiveClosureAgreeOnMixedGraphs() throws Exception {
        Reporter port = ServiceLoader.load(Reporter.class).findFirst().orElseThrow();
        Random random = new Random(20261219L);
        EnumSet<Resolution> observed = EnumSet.noneOf(Resolution.class);
        for (int sample = 0; sample < 96; sample++) {
            int n = 2 + random.nextInt(7);
            List<Pack> packs = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                List<Need> needs = new ArrayList<>();
                for (int j = random.nextInt(5); j > 0; j--) {
                    if (random.nextInt(4) == 0) {
                        // Even a named module whose literal resembles a present header remains external.
                        needs.add(new Need("", null, uuid(random.nextInt(n)), "1.0.0-beta"));
                    } else {
                        needs.add(new Need(uuid(random.nextInt(n + 2)), v(random.nextInt(2)), "", ""));
                    }
                }
                packs.add(new Pack("p" + i + "/manifest.json", "Paquete " + i, uuid(random.nextInt(n)), v(random.nextInt(2)),
                    List.of(new Component("data", uuid(n + 9), v(1))), needs));
            }
            var files = packs.stream().map(p -> new Entry(p.manifest(), 256, "a".repeat(64), Family.MANIFEST, List.of())).toList();
            var input = new Inventory(SCHEMA, Layout.DIRECTORY, packs, files);
            var report = port.render(input).report();
            assertSame(input, report.inventory());
            var expected = new ArrayList<Edge>();
            var issues = new ArrayList<Location>();
            boolean[][] connected = new boolean[n][n];
            for (int i = 0; i < n; i++) {
                connected[i][i] = true;
                Pack src = packs.get(i);
                for (int j = 0; j < src.dependencies().size(); j++) {
                    Need need = src.dependencies().get(j);
                    var match = new ArrayList<Pack>();
                    if (!need.uuid().isEmpty()) for (int k = 0; k < n; k++) {
                        if (packs.get(k).uuid().equals(need.uuid())) {
                            connected[i][k] = connected[k][i] = true;
                            match.add(packs.get(k));
                        }
                    }
                    Resolution result = need.uuid().isEmpty() ? Resolution.EXTERNAL : switch (match.size()) {
                        case 0 -> Resolution.MISSING;
                        case 1 -> need.version().equals(match.getFirst().version()) ? Resolution.MATCH : Resolution.VERSION;
                        default -> Resolution.AMBIGUOUS;
                    };
                    observed.add(result);
                    var targets = match.stream().map(Pack::manifest).toList();
                    expected.add(new Edge(src.manifest(), j, result, targets));
                    if (result != Resolution.EXTERNAL && result != Resolution.MATCH)
                        issues.add(new Location("DEP-" + result, src.manifest(), "/dependencies/" + j));
                }
            }
            for (Pack src : packs) {
                if (packs.stream().filter(p -> p.uuid().equals(src.uuid())).count() > 1)
                    issues.add(new Location("PACK-DUPLICATE", src.manifest(), "/header/uuid"));
            }
            // Deliberately different from a production disjoint-set algorithm.
            for (int through = 0; through < n; through++) for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++) connected[i][j] |= connected[i][through] && connected[through][j];
            for (int i = 1; i < n; i++) if (!connected[0][i]) {
                issues.add(new Location("PACK-SEPARATE", packs.get(i).manifest(), "/header/uuid"));
                break;
            }
            assertEquals(expected, report.edges(), "case " + sample);
            assertEquals(issues, report.issues().stream().map(x -> new Location(x.code(), x.source(), x.pointer())).toList(),
                "case " + sample);
            assertEquals(issues.isEmpty() ? Status.COMPLETE : Status.ISSUES, report.status());
        }
        assertEquals(EnumSet.allOf(Resolution.class), observed);
    }
}
