package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Test-side semantic witnesses, scoped to declaration records rather than a bag of words.
 * Non-declaration prose is irrelevant. The shared examples carry candidates inline;
 * the installed C reporter uses consecutive, labeled candidate records. */
final class DeclarationWitness {
    private record Block(String row, List<String> following) {}
    private record Origin(String manifest, int index) {
        String trace() { return manifest + "/dependencies/" + index; }
    }

    static void check(Report report, String log) {
        var expected = new HashMap<Origin, Edge>();
        for (Edge e : report.edges()) {
            var key = new Origin(e.manifest(), e.index());
            assertNull(expected.put(key, e), () -> "repeated report edge " + key);
        }
        Map<String, Pack> packs = new HashMap<>();
        for (Pack p : report.inventory().packs()) packs.put(p.manifest(), p);
        var unread = blocks(log);
        for (Pack owner : report.inventory().packs()) {
            for (int i = 0; i < owner.dependencies().size(); i++) {
                var key = new Origin(owner.manifest(), i);
                var e = expected.remove(key);
                assertNotNull(e, () -> "no report edge for " + key);
                // Strip the entire, known name when present: a name can itself contain separators.
                String named = "Dependencia de " + owner.name() + " · " + key.trace() + " · ";
                String compact = "Dependencia " + key.trace() + " ";
                var matches = unread.stream().filter(b -> b.row().startsWith(named)
                    || b.row().startsWith(compact)).toList();
                assertEquals(1, matches.size(), () -> "one declaration row required for " + key);
                Block block = matches.getFirst();
                unread.remove(block);
                boolean labeled = block.row().startsWith(named);
                String fields = block.row().substring((labeled ? named : compact).length());
                Need need = owner.dependencies().get(i);
                String selector = need.version() == null ? need.module() : need.uuid();
                String version = need.version() == null ? need.requirement() : dotted(need.version());
                // Consume complete typed values in THIS declaration. A diagnostic, a different row,
                // a numeric prefix or translated explanation cannot supply a missing field.
                String separator = labeled ? " · " : " ";
                String selectorLabel = !labeled ? "" : need.version() == null ? "módulo " : "UUID ";
                String versionLabel = !labeled ? "" : need.version() == null ? "requisito " : "versión requerida ";
                fields = consume(fields, selectorLabel + selector + separator, key);
                fields = consume(fields, versionLabel + version + separator, key);
                String rest = consume(fields, e.resolution().name(), key);
                if (labeled) {
                    assertTrue(rest.isEmpty() || (rest.startsWith(" (") && rest.endsWith(")")),
                        () -> "resolution is not a complete field at " + key);
                    checkFollowing(e.candidates(), block.following(), packs, key);
                } else {
                    // The compact known answer is another legal layout; do not compare its prose,
                    // whole lines, inventory order in the log, or full log to the golden string.
                    for (String c : e.candidates()) rest = consume(rest, " " + c, key);
                    assertEquals("", rest, () -> "unexpected inline candidate or resolution suffix at " + key);
                    assertTrue(block.following().isEmpty(), () -> "unexpected additional candidate at " + key);
                }
            }
        }
        assertTrue(expected.isEmpty(), "report edge without a declared need");
        assertTrue(unread.isEmpty(), "human declaration without a need or duplicate row");
    }

    private static ArrayList<Block> blocks(String log) {
        var result = new ArrayList<Block>();
        Block active = null;
        for (String line : log.lines().toList()) {
            if (line.startsWith("Dependencia ")) {
                active = new Block(line, new ArrayList<>());
                result.add(active);
            } else if (line.startsWith("  Candidato: ")) {
                assertNotNull(active, "candidate without adjacent declaring row");
                active.following().add(line.substring("  Candidato: ".length()));
            } else {
                active = null;
            }
        }
        return result;
    }

    private static void checkFollowing(List<String> expected, List<String> following,
            Map<String, Pack> packs, Origin key) {
        assertEquals(expected.size(), following.size(), () -> "candidate count at " + key);
        for (int i = 0; i < expected.size(); i++) {
            String path = expected.get(i);
            Pack target = packs.get(path);
            assertNotNull(target, () -> "unknown candidate at " + key);
            String rest = consume(following.get(i), path + " · ", key);
            rest = consume(rest, target.name() + " · ", key);
            assertEquals("versión " + dotted(target.version()), rest, () -> "candidate version at " + key);
        }
    }

    private static String consume(String remaining, String value, Origin key) {
        assertTrue(remaining.startsWith(value), () -> "missing or changed declaration field at " + key);
        return remaining.substring(value.length());
    }

    private static String dotted(Version v) { return v.major() + "." + v.minor() + "." + v.patch(); }
    private DeclarationWitness() {}
}
