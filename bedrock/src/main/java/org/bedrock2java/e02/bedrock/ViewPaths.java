package org.bedrock2java.e02.bedrock;

import static org.bedrock2java.inspect.Inspection.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Virtual names only: no filesystem paths, normalization or archive access. */
final class ViewPaths {
    private enum Kind { DIRECTORY, LEAF, CONTAINER }
    private record Seen(String spelling, Kind kind) {}
    private static final Pattern PORTABLE = Pattern.compile("[a-zA-Z0-9_. -]+");
    private static final Pattern DOS = Pattern.compile("con|prn|aux|nul|com[1-9]|lpt[1-9]");
    private final Map<String, Seen> nodes = new HashMap<>();
    private final Set<String> containers = new HashSet<>();
    private int directories;
    private boolean loose;

    /** Returns the enclosing virtual container key, or the empty string for loose members. */
    String record(String path, Layout layout, int leaves) throws Fault {
        if (path.isEmpty()) throw new Fault("PATH-001");
        if (path.length() > MAX_PATH) throw new Fault("LIMIT-001");
        String[] parts = path.split("/", -1);
        if (parts.length > MAX_DEPTH) throw new Fault("LIMIT-001");
        String prefix = "", container = "";
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            boolean last = i == parts.length - 1;
            boolean marker = part.endsWith("!");
            String name = marker ? part.substring(0, part.length() - 1) : part;
            String lower = portable(name);
            Kind kind = last ? Kind.LEAF : Kind.DIRECTORY;
            if (marker) {
                if (last || !lower.endsWith(".mcpack")) throw new Fault("PATH-001");
                if (layout == Layout.MCPACK || !container.isEmpty()) throw new Fault("ARCHIVE-001");
                kind = Kind.CONTAINER;
            } else if (last && reservedArchive(lower)) {
                throw new Fault("ARCHIVE-001");
            }
            String key = prefix + lower;
            Seen prior = nodes.putIfAbsent(key, new Seen(name, kind));
            if (prior != null && (!name.equals(prior.spelling()) || prior.kind() != kind))
                throw new Fault("PATH-001");
            if (prior == null && kind == Kind.DIRECTORY && ++directories > 2048)
                throw new Fault("LIMIT-001");
            if (marker) {
                container = key;
                containers.add(key);
                if (containers.size() > 32 || leaves + containers.size() > MAX_FILES)
                    throw new Fault("LIMIT-001");
            }
            prefix = key + (marker ? "!/" : "/");
        }
        if (container.isEmpty()) loose = true;
        return container;
    }

    void finish(Layout layout, int roots, Map<String,Integer> manifestsPerContainer) throws Fault {
        if (!containers.isEmpty() && loose) throw new Fault("ARCHIVE-001");
        if (layout == Layout.MCPACK && roots != 1) throw new Fault("PACK-001");
        for (String c : containers) {
            if (manifestsPerContainer.getOrDefault(c, 0) != 1) throw new Fault("PACK-001");
        }
    }

    private static String portable(String original) throws Fault {
        if (original.isEmpty() || !PORTABLE.matcher(original).matches()
                || original.startsWith(" ") || original.endsWith(" ") || original.endsWith("."))
            throw new Fault("PATH-001");
        String lower = original.toLowerCase(Locale.ROOT);
        int dot = lower.indexOf('.');
        String stem = (dot < 0 ? lower : lower.substring(0, dot)).stripTrailing();
        if (DOS.matcher(stem).matches()) throw new Fault("PATH-001");
        // The caller already removed the transport marker. Portable spelling is ASCII.
        if (original.length() > 64) throw new Fault("LIMIT-001");
        return lower;
    }

    private static boolean reservedArchive(String s) {
        return s.endsWith(".mcpack") || s.endsWith(".zip") || s.endsWith(".mcaddon");
    }
}
