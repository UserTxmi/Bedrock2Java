package org.bedrock2java.e02.app;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.bedrock2java.e02.app.InventoryReceipt.require;
import static org.bedrock2java.inspect.Inspection.*;

/**
 * A witness is a local mention of the declaring manifest, selector, requested version and
 * standalone resolution. Literal order, surrounding prose and the spelling of the introduction
 * are irrelevant. A literal dependency index, when shown, restricts the eligible declaration.
 * The candidates may be displayed afterwards. Do not use a pack header, a reverse edge or an
 * issue code to supply fields missing from the declaration. Nothing here calculates a resolution.
 */
final class DependencyWitnesses {
    private static final String POINTER = "/dependencies/";
    private static final Resolution[] LABELS = Resolution.values();
    private record Key(String selector, String version, Resolution label) {}
    private record Source(String path, int offset, int count, Map<Key, BitSet> needs) {}
    private record Address(int end, int index) {}
    private enum Kind { LABEL, PATH, VALUE }
    private final List<Source> sources = new ArrayList<>();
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
            if (count != 0) sources.add(new Source(pack.manifest(), offset - count, count, needs));
        }
        witnesses = new DistinctWitnesses(offset);
    }

    void verify(String log) throws InterruptedException, Fault {
        int line = 0;
        while (!witnesses.complete() && line < log.length()) {
            time.check();
            int end = log.indexOf('\n', line); // BundleReceipt already checked the LF terminator.
            require(end >= 0);
            for (int start = line; start < end && !witnesses.complete();) {
                int next = nextWitness(log, start, end);
                if (next < 0) break;
                start = next; // Never reuse these characters, even for two identical declarations.
            }
            line = end + 1;
        }
        require(witnesses.complete());
    }

    /** Consume the earliest complete, non-overlapping mention; no array of untrusted lines. */
    private int nextWitness(String log, int start, int end) throws InterruptedException, Fault {
        time.check();
        if (end - start < shortest) return -1;
        int[] labels = new int[LABELS.length];
        boolean any = false;
        for (var label : LABELS) {
            int pos = markerEnd(log, label.name(), start, end, Kind.LABEL);
            labels[label.ordinal()] = pos;
            any |= pos >= 0;
        }
        if (!any) return -1;
        int earliest = Integer.MAX_VALUE;
        var options = new BitSet();
        for (var pack : sources) {
            time.check();
            int sourceEnd = markerEnd(log, pack.path(), start, end, Kind.PATH);
            if (sourceEnd < 0) continue;
            for (var item : pack.needs().entrySet()) {
                var k = item.getKey();
                int resolution = labels[k.label().ordinal()];
                if (resolution < 0 || resolution > earliest) continue;
                int selector = markerEnd(log, k.selector(), start, end, Kind.VALUE);
                if (selector < 0 || selector > earliest) continue;
                int version = markerEnd(log, k.version(), start, end, Kind.VALUE);
                if (version < 0) continue;
                int core = Math.max(Math.max(selector, version), Math.max(resolution, sourceEnd));
                Address source = address(log, start, end, core, sourceEnd);
                if (source.index() >= pack.count()) continue;
                int slot = pack.offset() + source.index();
                if (source.index() >= 0 && !item.getValue().get(slot)) continue;
                int finish = Math.max(core, source.end());
                if (finish > earliest) continue;
                if (finish < earliest) { options.clear(); earliest = finish; }
                if (source.index() < 0) options.or(item.getValue()); else options.set(slot);
            }
        }
        if (options.isEmpty()) return -1;
        witnesses.offer(options, time);
        return earliest;
    }

    /** Handle both concatenated and separately printed pointers; their wording isn't parsed. */
    private Address address(String log, int start, int end, int coreEnd, int pathEnd)
            throws InterruptedException, Fault {
        int p = pathEnd;
        // A space-separated pointer immediately after the source belongs to it too.
        while (p < end && Character.isWhitespace(log.charAt(p))) {
            if ((p & 1023) == 0) time.check();
            p++;
        }
        if (!log.startsWith(POINTER, p)) {
            p = log.indexOf(POINTER, start, coreEnd);
            while (p >= 0 && p != start && pathPart(log.charAt(p - 1))) {
                time.check();
                p = log.indexOf(POINTER, p + POINTER.length(), coreEnd);
            }
            if (p < 0) return new Address(pathEnd, -1);
        }
        int first = p + POINTER.length();
        int i = first;
        while (i < end && log.charAt(i) >= '0' && log.charAt(i) <= '9' && i - first <= 2) i++;
        boolean valid = i > first && i - first <= 2 && (i - first == 1 || log.charAt(first) != '0')
                && (i == end || !wordPart(log.charAt(i)));
        int index = valid ? Integer.parseInt(log, first, i, 10) : Integer.MAX_VALUE;
        return new Address(Math.max(i, pathEnd), index);
    }

    private int markerEnd(String s, String marker, int from, int end, Kind kind) throws InterruptedException, Fault {
        for (int p = from; (p = s.indexOf(marker, p, end)) >= 0; p++) {
            time.check();
            int q = p + marker.length();
            if (p != from && joined(s, p - 1, from, end, kind, true)) continue;
            boolean pointer = kind == Kind.PATH && s.startsWith(POINTER, q);
            if (q != end && !pointer && joined(s, q, from, end, kind, false)) continue;
            return q;
        }
        return -1;
    }

    private static boolean joined(String s, int pos, int start, int end, Kind kind, boolean left) {
        char c = s.charAt(pos);
        if (wordPart(c)) return true;
        if (kind == Kind.LABEL) return false;
        if (c == '/' || c == '!' && kind == Kind.PATH) return true;
        int beyond = left ? pos - 1 : pos + 1;
        return c == '.' && beyond >= start && beyond < end && wordPart(s.charAt(beyond));
    }

    private static boolean wordPart(char c) { return Character.isLetterOrDigit(c) || c == '-' || c == '_'; }
    private static boolean pathPart(char c) { return wordPart(c) || c == '.' || c == '/' || c == '!'; }
}
