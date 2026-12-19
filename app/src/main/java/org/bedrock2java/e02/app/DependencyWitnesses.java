package org.bedrock2java.e02.app;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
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
    private record Source(Pack pack, int offset, int count, Map<Key, BitSet> needs) {
        String path() { return pack.manifest(); }
        String name() { return pack.name(); }
    }
    private static final int[][] ORDERS = {{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}};
    private final List<Source> sources = new ArrayList<>();
    private final List<Issue> issues;
    private final Set<String> candidates = new LinkedHashSet<>();
    private final Set<DisplayWitnesses.Literal> markers = new LinkedHashSet<>();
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
                candidates.addAll(e.candidates());
                var k = n.version() == null ? new Key(n.module(), n.requirement(), e.resolution())
                        : new Key(n.uuid(), VisibleReceipt.version(n.version()), e.resolution());
                shortest = Math.min(shortest, Math.max(pack.manifest().length(), k.selector().length()));
                needs.computeIfAbsent(k, unused -> new BitSet()).set(offset - 1);
            }
            int count = pack.dependencies().size();
            sources.add(new Source(pack, offset - count, count, needs));
            if (count == 0) continue;
            markers.add(new DisplayWitnesses.Literal(pack.manifest(), Kind.PATH));
            for (var k : needs.keySet()) for (int i = 0; i < 3; i++)
                markers.add(new DisplayWitnesses.Literal(k.field(i), i == 2 ? Kind.LABEL : Kind.VALUE));
        }
        witnesses = new DistinctWitnesses(offset);
    }

    void verify(String log) throws InterruptedException, Fault {
        var layouts = new DisplayLayouts();
        var occupied = DiagnosticSpans.reserve(issues, log, time);
        for (var src : sources) {
            time.check();
            // A display owned by one pack can also contain evidence for a different pack.
            if (markers.stream().anyMatch(m -> src.name().contains(m.value()))) {
                var display = new DisplayWitnesses(src.pack(), candidates.contains(src.path()), markers, time);
                display.reserve(log, occupied, layouts, (line, lo, hi) -> {
                    var proof = new Choices(hi);
                    locate(line, lo, src, proof);
                    return !proof.options.isEmpty();
                });
            }
        }
        for (int first = 0; !witnesses.complete() && first < log.length();) {
            time.check();
            int end = log.indexOf('\n', first);
            require(end >= 0);
            if (end - first >= shortest) {
                var alternatives = layouts.forRow(first);
                if (alternatives.isEmpty())
                    assign(new WitnessLine(log, first, end, occupied, time), first, end, null);
                else {
                    List<BitSet> plan = new ArrayList<>();
                    for (var held : alternatives) {
                        List<BitSet> attempt = new ArrayList<>();
                        assign(new WitnessLine(log, first, end, occupied, held, time), first, end, attempt);
                        plan = DisplayLayouts.combine(plan, attempt);
                    }
                    for (var observation : plan) witnesses.offer(observation, time);
                }
            }
            first = end + 1;
        }
        require(witnesses.complete());
    }

    /** Every feasible slot in an independent observation goes to the augmenting matcher.
     * The earliest finish helps find a *second disjoint observation*, not select a slot.
     * When there really are two mentions on a physical line, enlarge the first window
     * up to the second one's support and recompute its alternatives inside that window. */
    private void assign(WitnessLine line, int start, int end, List<BitSet> plan) throws InterruptedException, Fault {
        while (start < end && !witnesses.complete() && (plan == null || plan.size() < witnesses.capacity())) {
            var all = choices(line, start, end);
            if (all.options.isEmpty()) return;
            if (end - all.earliestEnd < shortest) { offer(all.options, plan); return; }
            var suffix = choices(line, all.earliestEnd, end);
            if (suffix.options.isEmpty()) { offer(all.options, plan); return; }
            int split = suffix.supportStart;
            var first = choices(line, start, split);
            offer(first.options, plan);
            start = split;
        }
    }

    private void offer(BitSet observation, List<BitSet> plan) throws Fault, InterruptedException {
        if (plan == null) witnesses.offer(observation, time); else plan.add(observation);
    }

    private Choices choices(WitnessLine line, int start, int end) throws InterruptedException, Fault {
        var any = new Choices(end);
        for (var src : sources) {
            time.check();
            locate(line, start, src, any);
        }
        return any;
    }

    private void locate(WitnessLine line, int start, Source src, Choices next) throws InterruptedException, Fault {
        if (src.count == 0) return;
        for (int at = start; at < next.limit;) {
            var path = line.find(src.path(), at, Kind.PATH);
            if (path == null || path.to() > next.limit) break;
            at = path.from() + 1;
            var location = line.location(path);
            if (location.index() >= src.count || location.span().to() > next.limit
                    || !line.available(location.span())) continue;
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
        final int limit;
        final BitSet options = new BitSet();
        int earliestEnd = Integer.MAX_VALUE;
        int supportStart;
        Choices(int limit) { this.limit = limit; }
        void grant(int begin, int finish, int slot, BitSet group) {
            if (slot < 0) options.or(group); else options.set(slot);
            if (finish < earliestEnd || finish == earliestEnd && begin > supportStart) {
                earliestEnd = finish;
                supportStart = begin;
            }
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
            while (pos < next.limit) {
                var s = line.find(value, pos, role == 2 ? Kind.LABEL : Kind.VALUE);
                if (s == null || s.to() > next.limit) return null;
                if (!s.overlaps(origin.span())) return s;
                pos = s.from() + 1;
            }
            return null;
        }

        private void complete(Span[] fields) throws Fault, InterruptedException {
            int begin = origin.span().from(), finish = origin.span().to();
            for (var s : fields) { begin = Math.min(begin, s.from()); finish = Math.max(finish, s.to()); }
            int index = origin.index();
            if (index >= 0) {
                next.grant(begin, finish, src.offset + index, group);
            } else {
                var slots = new SourceSlots(src.offset, src.count, group);
                var eligible = line.detached(start, finish, slots, src.name(), fields);
                if (!eligible.isEmpty()) next.grant(line.supportStart(start, begin), finish, -1, eligible);
            }
        }
    }
}
