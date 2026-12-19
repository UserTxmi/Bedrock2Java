package org.bedrock2java.e02.bedrock;

import static org.bedrock2java.inspect.Inspection.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Validates the entire immutable View and attributes every leaf before extracting any byte arrays. */
public final class ViewDiscovery {
    private ViewDiscovery() {}

    public record Leaf(String path, String relative, Payload payload) {}
    public record Discovery(List<Leaf> leaves) {
        public Discovery { leaves = List.copyOf(leaves); }
    }


    public static Discovery scan(View view, Budget budget) throws Fault, InterruptedException {
        budget.check();
        if (view == null || !SCHEMA.equals(view.schema()) || view.layout() == null || view.files() == null)
            throw new Fault("CONTRACT-001");
        Map<?, ?> files = view.files();
        if (files.size() > MAX_FILES) throw new Fault("LIMIT-001");
        var paths = new ViewPaths();
        var observed = new TreeMap<String, Payload>();
        var roots = new TreeSet<String>();
        var manifestsPerContainer = new HashMap<String, Integer>();
        long total = 0;
        for (var e : files.entrySet()) {
            budget.check();
            if (!(e.getKey() instanceof String path) || !(e.getValue() instanceof Payload payload))
                throw new Fault("CONTRACT-001");
            String container = paths.record(path, view.layout(), files.size());
            int size = payload.size(); // inspect metadata before any data() call in the reader
            total += size;
            if (size > MAX_FILE || total > MAX_TOTAL) throw new Fault("LIMIT-001");
            observed.put(path, payload);
            if (path.equals("manifest.json") || path.endsWith("/manifest.json")) {
                roots.add(parent(path));
                if (roots.size() > MAX_PACKS) throw new Fault("LIMIT-001");
                manifestsPerContainer.merge(container, 1, Integer::sum);
            }
        }
        paths.finish(view.layout(), roots.size(), manifestsPerContainer);
        validateRoots(roots);
        List<Leaf> leaves = new ArrayList<>(files.size());
        for (var e : observed.entrySet()) {
            budget.check();
            String path = e.getKey();
            String owner = owner(path, roots);
            String relative = owner.isEmpty() ? path : path.substring(owner.length() + 1);
            leaves.add(new Leaf(path, relative, e.getValue()));
        }
        return new Discovery(leaves);
    }

    private static String parent(String path) {
        int pos = path.lastIndexOf('/');
        return pos < 0 ? "" : path.substring(0, pos);
    }

    private static void validateRoots(TreeSet<String> roots) throws Fault {
        if (roots.isEmpty()) throw new Fault("PACK-001");
        for (String root : roots) {
            for (String cursor = root; !cursor.isEmpty();) {
                cursor = parent(cursor);
                if (roots.contains(cursor)) throw new Fault("PACK-001");
            }
        }
    }

    private static String owner(String path, TreeSet<String> roots) throws Fault {
        String cursor = parent(path);
        while (!roots.contains(cursor)) {
            if (cursor.isEmpty()) throw new Fault("PACK-001");
            cursor = parent(cursor);
        }
        return cursor;
    }
}
