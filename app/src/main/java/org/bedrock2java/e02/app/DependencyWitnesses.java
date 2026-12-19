package org.bedrock2java.e02.app;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.bedrock2java.e02.app.InventoryReceipt.require;
import static org.bedrock2java.e02.app.WitnessLine.*;
import static org.bedrock2java.inspect.Inspection.*;

/** Matches roles, not vocabulary or prose. Every bound field needs its own span of unchanged
 * text. In particular identical selector, requirement and resolution values need as many
 * independent occurrences as there are roles. The matched report owns the graph. */
final class DependencyWitnesses {
    record Key(String selector, String version, Resolution label) {
        String field(int role) { return role == 0 ? selector : role == 1 ? version : label.name(); }
    }
    private record Source(String path, String name, int offset, int count, Map<Key, BitSet> needs) {}
    private static final int[][] ORDERS = {{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}};
    private final List<Source> sources = new ArrayList<>();
    private final List<Issue> issues;
    @FunctionalInterface
    interface Checkpoint { void check() throws InterruptedException, Fault; }
    private final Checkpoint time;
    private int shortest = Integer.MAX_VALUE;
    private final DistinctWitnesses witnesses;

    DependencyWitnesses(Report report, InspectTime time) throws InterruptedException, Fault {
        this(report, time::check);
    }

    DependencyWitnesses(Report report, Checkpoint time) throws InterruptedException, Fault {
        this.time = time;
        int offset = 0;
        issues = report.issues();
        for (var pack : report.inventory().packs()) {
            time.check();
            Map<Key, BitSet> needs = new LinkedHashMap<>();
            for (var n : pack.dependencies()) {
                var e = report.edges().get(offset++);
                var k = n.version() == null ? new Key(n.module(), n.requirement(), e.resolution())
                        : new Key(n.uuid(), VisibleReceipt.version(n.version()), e.resolution());
                shortest = Math.min(shortest, Math.max(pack.manifest().length(), k.selector().length()));
                needs.computeIfAbsent(k, unused -> new BitSet()).set(offset - 1);
            }
            int count = pack.dependencies().size();
            if (count != 0) sources.add(new Source(pack.manifest(), pack.name(), offset - count, count, needs));
        }
        witnesses = new DistinctWitnesses(offset);
    }

    void verify(String log) throws InterruptedException, Fault {
        var diagnostics = DiagnosticSpans.reserve(issues, log, time);
        for (int first = 0; !witnesses.complete() && first < log.length();) {
            time.check();
            int end = log.indexOf('\n', first); // The enclosing receipt already checked the LF terminator.
            require(end >= 0);
            if (end - first >= shortest) {
                var line = new WitnessLine(log, first, end, diagnostics, time);
                for (int start = first; start < end && !witnesses.complete();) {
                    var next = new Choices();
                    for (var source : sources) {
                        time.check();
                        locate(line, start, source, next);
                    }
                    if (next.options.isEmpty()) break;
                    witnesses.offer(next.options, time);
                    start = next.end; // A second declaration cannot reuse these characters.
                }
            }
            first = end + 1;
        }
        require(witnesses.complete());
    }

    /** Try each occurrence that could still finish an earliest witness; neither first nor last
     * appearance identifies provenance. An index belongs to its own source occurrence. */
    private void locate(WitnessLine line, int start, Source src, Choices next) throws InterruptedException, Fault {
        for (int at = start; at < next.end;) {
            var path = line.find(src.path, at, Kind.PATH);
            if (path == null || path.from() >= next.end) break;
            at = path.from() + 1;
            var location = line.location(path);
            if (location.index() >= src.count || !line.available(location.span())) continue;
            bind(line, start, src, location, next);
        }
    }

    private void bind(WitnessLine line, int start, Source src, Location location, Choices next)
            throws InterruptedException, Fault {
        for (var item : src.needs.entrySet()) {
            time.check();
            if (location.index() >= 0 && !item.getValue().get(src.offset + location.index())) continue;
            new Binding(line, start, src, location, item.getKey(), item.getValue(), next).offer();
        }
    }

    private static final class Choices {
        int end = Integer.MAX_VALUE;
        final BitSet options = new BitSet();
        void grant(int finish, int slot, BitSet group) {
            if (finish > end) return;
            if (finish < end) { options.clear(); end = finish; }
            if (slot < 0) options.or(group); else options.set(slot);
        }
    }

    private record Binding(WitnessLine line, int start, Source src, Location origin, Key key, BitSet group,
                           Choices next) {
        void offer() throws Fault, InterruptedException {
            Span[] fields = new Span[3];
            for (int role = 0; role < fields.length; role++) {
                fields[role] = find(role, start);
                if (fields[role] == null) return;
            }
            if (!fields[0].overlaps(fields[1]) && !fields[0].overlaps(fields[2]) && !fields[1].overlaps(fields[2])) {
                complete(fields);
                return;
            }
            // Overlapping literal occurrences: for each of the six possible role orders,
            // earliest-end scheduling gives the earliest three disjoint spans in that order.
            for (int[] order : ORDERS) {
                int pos = start;
                for (int role : order) {
                    fields[role] = find(role, pos);
                    if (fields[role] == null) break;
                    pos = fields[role].to();
                    if (role == order[2]) complete(fields);
                }
            }
        }

        private Span find(int role, int pos) throws Fault, InterruptedException {
            String value = key.field(role);
            while (pos < next.end) {
                var s = line.find(value, pos, role == 2 ? Kind.LABEL : Kind.VALUE);
                if (s == null || s.to() > next.end) return null;
                if (!s.overlaps(origin.span())) return s;
                pos = s.from() + 1;
            }
            return null;
        }

        private void complete(Span[] fields) throws Fault, InterruptedException {
            int finish = origin.span().to();
            for (var s : fields) finish = Math.max(finish, s.to());
            int index = origin.index();
            if (index >= 0) {
                next.grant(finish, src.offset + index, group);
            } else {
                var slots = new SourceSlots(src.offset, src.count, group);
                var eligible = line.detached(start, finish, slots, src.name, fields);
                if (!eligible.isEmpty()) next.grant(finish, -1, eligible);
            }
        }
    }
}
