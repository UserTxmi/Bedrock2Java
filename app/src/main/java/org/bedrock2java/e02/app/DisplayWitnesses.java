package org.bedrock2java.e02.app;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import static org.bedrock2java.e02.app.WitnessLine.*;
import static org.bedrock2java.inspect.Inspection.*;

/** A repeated piece of literal display context can identify a name occurrence without
 * assigning any meaning to the surrounding words. Learn a leading/trailing frame only
 * from an independently complete declaration of this pack entirely outside the display.
 * If two rows show the identical frame, reserve only the offset attested in that frame.
 * No particular frame, field order, separator, or repeated name is required of a reporter. */
final class DisplayWitnesses {
    interface Proof {
        boolean complete(WitnessLine line, int from, int to) throws InterruptedException, Fault;
    }
    private static final class Seen {
        final int first;
        boolean repeated, separate;
        Seen(int first) { this.first = first; }
    }
    record Literal(String value, Kind kind) {}
    private final Pack pack;
    private final boolean isCandidate;
    private final Set<Literal> markers;
    private final BitSet captionNames = new BitSet();
    private final DependencyWitnesses.Checkpoint time;
    private final Map<String, Seen> leading = new HashMap<>(), trailing = new HashMap<>();
    private Span heading;
    private int headingWidth = Integer.MAX_VALUE;

    DisplayWitnesses(Pack pack, boolean isCandidate, Set<Literal> markers, DependencyWitnesses.Checkpoint time) {
        this.isCandidate = isCandidate;
        this.markers = markers;
        this.pack = pack;
        this.time = time;
    }

    void reserve(String log, BitSet occupied, DisplayLayouts layouts, Proof proof) throws InterruptedException, Fault {
        scan(log, occupied, layouts, proof);
        // One attested compact pack heading. Its name is not an additional relationship.
        if (heading != null) occupied.set(heading.from(), heading.to());
        occupied.or(captionNames);
        scan(log, occupied, layouts, null);
    }

    private void scan(String text, BitSet occupied, DisplayLayouts layouts, Proof learn) throws InterruptedException, Fault {
        String name = pack.name();
        for (int lo = 0; lo < text.length();) {
            time.check();
            int hi = text.indexOf('\n', lo);
            if (hi < 0) throw new Fault("CONTRACT-001");
            int start = text.indexOf(name, lo, hi);
            if (start >= 0 && text.indexOf(pack.manifest(), lo, hi) >= 0) {
                int last = text.lastIndexOf(name, hi - name.length());
                var first = new Span(start, start + name.length());
                var tail = new Span(last, last + name.length());
                var line = new WitnessLine(text, lo, hi, occupied, time);
                if (learn != null) {
                    identity(line, lo, first);
                    if (!first.equals(tail)) identity(line, lo, tail);
                }
                boolean headFrame = text.indexOf(pack.manifest(), first.to(), hi) >= 0
                        && frame(leading, text.substring(lo, first.to()), line, first, first.to(), hi, lo, learn);
                boolean tailFrame = text.indexOf(pack.manifest(), lo, tail.from()) >= 0
                        && frame(trailing, text.substring(tail.from(), hi), line, tail, lo, tail.from(), lo, learn);
                if (headFrame && tailFrame && !first.equals(tail))
                    layouts.either(lo, first, tail);
                else if (headFrame) occupied.set(first.from(), first.to());
                else if (tailFrame) occupied.set(tail.from(), tail.to());
            }
            lo = hi + 1;
        }
    }

    private static boolean frame(Map<String, Seen> frames, String literal, WitnessLine line, Span name,
                              int from, int to, int row, Proof learn) throws Fault, InterruptedException {
        if (learn == null) {
            Seen fact = frames.get(literal);
            return fact != null && fact.repeated && fact.separate;
        } else {
            var fact = frames.computeIfAbsent(literal, unused -> new Seen(row));
            fact.repeated |= fact.first != row;
            if (!fact.separate && line.available(name)) fact.separate = learn.complete(line, from, to);
            return false;
        }
    }

    private void identity(WitnessLine line, int lo, Span name) throws InterruptedException, Fault {
        var path = outside(line, lo, pack.manifest(), Kind.PATH, name);
        var version = outside(line, lo, VisibleReceipt.version(pack.version()), Kind.VALUE, name);
        if (path == null || version == null || path.overlaps(version) || line.location(path).index() != -1) return;
        // A candidate caption can show exactly its target path, name and version without
        // making another declaration. If those three separate identity fields already
        // account for *all* apparent edge markers here, the display cannot witness both.
        // A real unindexed edge with its own independent selector is not such a caption.
        if (isCandidate && !extraMarker(line, lo, path, name, version))
            captionNames.set(name.from(), name.to());
        var id = outside(line, lo, pack.uuid(), Kind.VALUE, name);
        if (id == null || path.overlaps(id) || id.overlaps(version)) return;
        int a = Math.min(Math.min(path.from(), id.from()), Math.min(version.from(), name.from()));
        int b = Math.max(Math.max(path.to(), id.to()), Math.max(version.to(), name.to()));
        if (b - a < headingWidth) { heading = name; headingWidth = b - a; }
    }

    private boolean extraMarker(WitnessLine line, int from, Span path, Span name, Span version)
            throws InterruptedException, Fault {
        for (var marker : markers) {
            time.check();
            for (int next = from;;) {
                var s = line.find(marker.value(), next, marker.kind());
                if (s == null) break;
                if (!s.overlaps(name) && !s.overlaps(path) && !s.overlaps(version)) return true;
                next = s.from() + 1;
            }
        }
        return false;
    }

    private static Span outside(WitnessLine line, int from, String value, Kind kind, Span name)
            throws Fault, InterruptedException {
        for (Span span; (span = line.find(value, from, kind)) != null; from = span.from() + 1)
            if (!span.overlaps(name)) return span;
        return null;
    }
}
