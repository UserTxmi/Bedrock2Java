package org.bedrock2java.e01.host;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.bedrock2java.inspect.Inspection;
import org.bedrock2java.inspect.Inspection.Payload;
import static org.bedrock2java.inspect.Inspection.*;

/** One inspection-wide ledger: reserve declared lengths before reading/decoding.
 * Callers also verify the exact received length and (for archives) the checksum. */
final class InspectBudget {
    static final int MAX_ARCHIVE = 16 * MIB;
    static final int MAX_DIRS = 2048;
    final Map<String, Payload> files = new TreeMap<>();
    private final long deadline;
    private long physicalAndExpanded, leafBytes, centralBytes;
    private int members, directories, containers;

    InspectBudget(long deadline) { this.deadline = deadline; }
    static HostFailure archive() { return new HostFailure("ARCHIVE-001"); }
    static void time(long deadline) throws HostFailure, InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (deadline - System.nanoTime() <= 0) throw HostFailure.limit();
    }
    void time() throws HostFailure, InterruptedException { time(deadline); }
    void bytes(long size) throws HostFailure {
        if (size < 0 || size > 64L * MIB - physicalAndExpanded) throw HostFailure.limit();
        physicalAndExpanded += size;
    }
    void central(long size) throws HostFailure {
        if (size < 0 || size > 4L * MIB - centralBytes) throw HostFailure.limit();
        centralBytes += size;
    }
    void physicalArchive(long size) throws HostFailure {
        if (size > MAX_ARCHIVE) throw HostFailure.limit();
        bytes(size);
    }
    private static final Pattern CHARS = Pattern.compile("[a-zA-Z0-9_. -]+");
    private static final Pattern DEVICE = Pattern.compile("(?i:CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])");

    static void component(String name) throws HostFailure {
        if (!CHARS.matcher(name).matches() || name.startsWith(" ") || name.endsWith(" ") || name.endsWith("."))
            throw HostFailure.path();
        if (name.length() > 64) throw HostFailure.limit();
        int dot = name.indexOf('.');
        String stem = (dot < 0 ? name : name.substring(0, dot)).stripTrailing();
        if (DEVICE.matcher(stem).matches()) throw HostFailure.path();
    }
    static Layout archiveLayout(String name) throws HostFailure {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".zip")) return Layout.ZIP;
        if (lower.endsWith(".mcpack")) return Layout.MCPACK;
        if (lower.endsWith(".mcaddon")) return Layout.MCADDON;
        throw archive();
    }
    record Member(String virtual, int size, boolean container) {}

    /** A member name only indexes in-memory data. It is never used as an extraction path. */
    final class Layer {
        private record Name(String exact, boolean directory, boolean explicit) {}
        private final Map<String, Name> names = new HashMap<>();
        private final String prefix;
        private final boolean mayNest;
        private boolean hasLoose, hasInner;
        Layer(String prefix, boolean mayNest) { this.prefix = prefix; this.mayNest = mayNest; }
        private void register(String path, boolean directory) throws HostFailure {
            if (path.isEmpty()) throw HostFailure.path();
            if (prefix.length() + path.length() > Inspection.MAX_PATH) throw HostFailure.limit();
            String virtual = prefix + path;
            if (virtual.chars().filter(c -> c == '/').count() >= MAX_DEPTH) throw HostFailure.limit();
            int from = 0;
            while (true) {
                int end = path.indexOf('/', from);
                boolean last = end < 0;
                if (last) end = path.length();
                component(path.substring(from, end));
                String exact = path.substring(0, end);
                String key = exact.toLowerCase(Locale.ROOT);
                boolean dir = !last || directory;
                Name old = names.get(key);
                if (old == null) {
                    if (dir && ++directories > MAX_DIRS) throw HostFailure.limit();
                    names.put(key, new Name(exact, dir, last));
                } else {
                    if (!exact.equals(old.exact) || old.directory != dir || (last && old.explicit))
                        throw HostFailure.path();
                    if (last) names.put(key, new Name(exact, dir, true));
                }
                if (last) return;
                from = end + 1;
            }
        }
        void dir(String path) throws HostFailure { register(path, true); }
        Member file(String path, long size) throws HostFailure {
            register(path, false);
            if (++members > MAX_FILES) throw HostFailure.limit();
            String lower = path.toLowerCase(Locale.ROOT);
            boolean nested = lower.endsWith(".mcpack");
            if (lower.endsWith(".mcaddon") || lower.endsWith(".zip") || (nested && !mayNest)) throw archive();
            if (nested) {
                if (hasLoose) throw archive();
                hasInner = true;
                if (++containers > 32 || size > MAX_ARCHIVE) throw HostFailure.limit();
            } else {
                if (hasInner) throw archive();
                hasLoose = true;
                if (size > MAX_FILE || size > MAX_TOTAL - leafBytes) throw HostFailure.limit();
                leafBytes += size;
            }
            bytes(size);
            return new Member(prefix + path, (int) size, nested);
        }
        void receive(Member member, byte[] data) throws java.io.IOException, InterruptedException {
            time();
            if (data.length != member.size()) throw archive();
            if (member.container()) {
                var inner = new Layer(member.virtual() + "!/", false);
                InspectArchive.read(data, InspectBudget.this, inner);
                if (!inner.hasLoose) throw new HostFailure("PACK-001");
            } else {
                files.put(member.virtual(), new Payload(data));
            }
        }
    }
}
