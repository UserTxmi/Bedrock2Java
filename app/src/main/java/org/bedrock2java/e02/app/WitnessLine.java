package org.bedrock2java.e02.app;

import java.util.BitSet;
import static org.bedrock2java.inspect.Inspection.*;

/** Source coordinates are UTF-16 offsets in the untouched log, not normalized tokens. */
final class WitnessLine {
    enum Kind { PATH, VALUE, LABEL }
    record Span(int from, int to) {
        boolean overlaps(Span other) { return other != null && from < other.to && other.from < to; }
    }
    record Location(Span span, int index) {}
    private static final String POINTER = "/dependencies/";
    private final String text;
    private final int first, end;
    private final DependencyWitnesses.Checkpoint time;
    private final BitSet reserved;
    private final Span[] displays;

    WitnessLine(String text, int first, int end, BitSet reserved, DependencyWitnesses.Checkpoint time) {
        this(text, first, end, reserved, null, time);
    }

    WitnessLine(String text, int first, int end, BitSet reserved, Span[] displays, DependencyWitnesses.Checkpoint time) {
        this.displays = displays;
        this.text = text;
        this.first = first;
        this.end = end;
        this.time = time;
        this.reserved = reserved;
    }

    private Span raw(String literal, int from) {
        int p = text.indexOf(literal, from, end);
        return p < 0 ? null : new Span(p, p + literal.length());
    }

    boolean available(Span s) {
        int p = reserved.nextSetBit(s.from);
        if (p >= 0 && p < s.to) return false;
        if (displays != null) for (var display : displays) if (s.overlaps(display)) return false;
        return true;
    }

    private boolean withinLiteral(Span s, String literal) {
        int len = literal.length();
        if (len < s.to - s.from) return false;
        int lo = Math.max(first, s.to - len), hi = Math.min(s.from, end - len);
        return lo <= hi && text.indexOf(literal, lo, hi + len) >= 0;
    }

    Span find(String literal, int from, Kind kind) throws InterruptedException, Fault {
        for (int i = from; i < end;) {
            Span s = raw(literal, i);
            if (s == null) return null;
            time.check();
            boolean attached = kind == Kind.PATH && text.startsWith(POINTER, s.to);
            if (available(s) && (s.from == first || !joined(s.from - 1, kind, true))
                    && (s.to == end || attached || !joined(s.to, kind, false))) return s;
            i = s.from + 1;
        }
        return null;
    }

    /** Inline pointer belongs to this occurrence of the manifest, never to another occurrence. */
    Location location(Span path) throws InterruptedException, Fault {
        int at = path.to;
        while (at < end && Character.isWhitespace(text.charAt(at))) {
            if ((at & 1023) == 0) time.check();
            at++;
        }
        if (!text.startsWith(POINTER, at)) return new Location(path, -1);
        return pointer(path.from, at);
    }

    /** Standalone pointers in this local evidence window are alternative addresses, never a
     * reason to take the first textual match. Prefer independent addresses over contextual
     * fragments. One optional display name is not required to be an address; if all apparent
     * pointers fit inside a single occurrence of that literal, the row may be unindexed.
     * A separate visible copy can supply an address without consuming the same span twice. */
    BitSet detached(int start, int finish, SourceSlots slots, String name, Span[] fields)
            throws Fault, InterruptedException {
        BitSet independent = null, contextual = null;
        int contextFrom = -1, contextTo = -1;
        for (int p = start; (p = text.indexOf(POINTER, p, finish)) >= 0; p += POINTER.length()) {
            time.check();
            if (p != first && pathPart(text.charAt(p - 1))) continue;
            var parsed = pointer(p, p);
            var span = parsed.span();
            if (!available(span) || overlapsAny(span, fields)) continue;
            if (withinLiteral(span, name)) {
                if (contextual == null) { contextual = new BitSet(); contextFrom = span.from; }
                contextTo = span.to;
                slots.add(contextual, parsed.index());
            } else {
                if (independent == null) independent = new BitSet();
                slots.add(independent, parsed.index());
            }
        }
        if (independent != null) return independent;
        if (contextual == null || withinLiteral(new Span(contextFrom, contextTo), name)) return slots.group();
        return contextual;
    }

    /** A detached address before the four mandatory roles may belong to this observation.
     * Keep it with its window rather than donating it to a preceding mention. */
    int supportStart(int start, int firstRole) {
        int p = text.indexOf(POINTER, start, firstRole);
        return p < 0 ? firstRole : p;
    }

    record SourceSlots(int offset, int count, BitSet group) {
        void add(BitSet matches, int index) {
            if (index < count && group.get(offset + index)) matches.set(offset + index);
        }
    }

    private static boolean overlapsAny(Span s, Span[] others) {
        for (var other : others) if (s.overlaps(other)) return true;
        return false;
    }

    private Location pointer(int start, int at) {
        int digits = at + POINTER.length(), i = digits;
        while (i < end && i - digits <= 2 && text.charAt(i) >= '0' && text.charAt(i) <= '9') i++;
        boolean valid = i > digits && i - digits <= 2 && (i - digits == 1 || text.charAt(digits) != '0')
                && (i == end || !wordPart(text.charAt(i)));
        return new Location(new Span(start, i), valid ? Integer.parseInt(text, digits, i, 10) : Integer.MAX_VALUE);
    }

    private boolean joined(int pos, Kind kind, boolean left) {
        char c = text.charAt(pos);
        if (wordPart(c)) return true;
        if (kind == Kind.LABEL) return false;
        if (c == '/' || c == '!' && kind == Kind.PATH) return true;
        int beyond = left ? pos - 1 : pos + 1;
        return c == '.' && beyond >= first && beyond < end && wordPart(text.charAt(beyond));
    }

    private static boolean wordPart(char c) { return Character.isLetterOrDigit(c) || c == '-' || c == '_'; }
    private static boolean pathPart(char c) { return wordPart(c) || c == '.' || c == '/' || c == '!'; }
}
