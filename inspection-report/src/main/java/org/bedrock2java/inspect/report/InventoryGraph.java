package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import java.util.*;

/** Recheck only observable inventory evidence. No input bytes, lookup, or dependency discovery. */
final class InventoryGraph {
    private InventoryGraph() {}
    static List<Edge> resolve(Inventory input, Budget budget) throws Fault, InterruptedException {
        budget.check();
        valid(input != null && SCHEMA.equals(input.schema()) && input.layout() != null);
        limit(input.packs().size() <= MAX_PACKS && input.files().size() <= MAX_FILES);
        valid(!input.packs().isEmpty() && (input.layout() != Layout.MCPACK || input.packs().size() == 1));
        Map<String,Pack> roots = new HashMap<>();
        Map<String,List<Pack>> byHeader = new HashMap<>();
        Set<String> containers = new HashSet<>();
        String previous = null;
        for (Pack p : input.packs()) {
            budget.check();
            InventoryPaths.spelling(p.manifest(), input.layout());
            String root = InventoryPaths.parent(p.manifest());
            valid((previous == null || previous.compareTo(p.manifest()) < 0)
                    && p.manifest().equals(root + "manifest.json") && roots.put(root,p) == null);
            int boundary = root.indexOf('!');
            if (boundary >= 0) valid(containers.add(root.substring(0, boundary)));
            previous = p.manifest();
            pack(p,budget);
            byHeader.computeIfAbsent(p.uuid(), k -> new ArrayList<>()).add(p);
        }
        InventoryPaths paths = new InventoryPaths();
        Set<String> seen = new HashSet<>();
        previous = null;
        long bytes = 0, definitions = 0;
        for (Entry e : input.files()) {
            budget.check();
            paths.add(e.path(), input.layout(), input.files().size());
            valid(previous == null || previous.compareTo(e.path()) < 0);
            previous = e.path();
            String parent = InventoryPaths.parent(e.path()), owner = null;
            while (true) {
                if (roots.containsKey(parent)) { valid(owner == null); owner = parent; }
                if (parent.isEmpty()) break;
                parent = InventoryPaths.parent(parent.substring(0,parent.length()-1));
            }
            valid(owner != null && e.bytes() >= 0 && e.family() != null && lowerHex(e.sha256(),64));
            bytes += e.bytes();
            definitions += e.definitions().size();
            limit(e.bytes() <= MAX_FILE && bytes <= MAX_TOTAL && definitions <= 4096);
            String relative = e.path().substring(owner.length());
            if (relative.equals("manifest.json")) seen.add(owner);
            FileProjection.validate(relative,e,budget);
        }
        valid(seen.size() == roots.size());
        List<Edge> edges = new ArrayList<>();
        for (Pack p : input.packs()) {
            for (int i = 0; i < p.dependencies().size(); i++) {
                budget.check();
                Need d = p.dependencies().get(i);
                List<Pack> candidates = byHeader.getOrDefault(d.uuid(),List.of());
                Resolution r = d.version() == null ? Resolution.EXTERNAL
                        : candidates.isEmpty() ? Resolution.MISSING
                        : candidates.size() > 1 ? Resolution.AMBIGUOUS
                        : candidates.getFirst().version().equals(d.version()) ? Resolution.MATCH : Resolution.VERSION;
                edges.add(new Edge(p.manifest(),i,r,candidates.stream().map(Pack::manifest).toList()));
            }
        }
        return List.copyOf(edges);
    }

    private static void pack(Pack p, Budget b) throws Fault, InterruptedException {
        text(p.name()); uuid(p.uuid()); version(p.version());
        limit(p.modules().size() <= 32 && p.dependencies().size() <= 64);
        valid(!p.modules().isEmpty());
        Set<String> ids = new HashSet<>(Set.of(p.uuid()));
        boolean resources = "resources".equals(p.modules().getFirst().type());
        for (Component m : p.modules()) {
            b.check(); uuid(m.uuid()); version(m.version());
            valid(ids.add(m.uuid()) && (resources ? "resources".equals(m.type())
                    : "data".equals(m.type()) || "script".equals(m.type())));
        }
        for (Need d : p.dependencies()) {
            b.check();
            if (d.version() == null) {
                valid("".equals(d.uuid())); text(d.module()); text(d.requirement());
            } else {
                valid("".equals(d.module()) && "".equals(d.requirement())); uuid(d.uuid()); version(d.version());
            }
        }
    }
    private static void version(Version v) throws Fault {
        valid(v != null && v.major() >= 0 && v.major() <= 65535 && v.minor() >= 0 && v.minor() <= 65535
                && v.patch() >= 0 && v.patch() <= 65535);
    }
    private static void uuid(String id) throws Fault {
        valid(id != null && id.length() == 36 && !id.equals("00000000-0000-0000-0000-000000000000"));
        for (int i=0;i<36;i++) valid((i==8 || i==13 || i==18 || i==23) ? id.charAt(i)=='-' : hex(id.charAt(i)));
    }
    private static boolean lowerHex(String s,int n) {
        if (s==null || s.length()!=n) return false;
        for (int i=0;i<n;i++) if (!hex(s.charAt(i))) return false;
        return true;
    }
    private static boolean hex(char c) { return (c>='0' && c<='9') || (c>='a' && c<='f'); }
    static void text(String s) throws Fault {
        valid(s != null);
        limit(s.length() <= 320);
        int count=0; boolean visible=false;
        for (int i=0;i<s.length();) {
            int cp = s.codePointAt(i); i += Character.charCount(cp);
            limit(++count <= 160);
            valid(!Character.isISOControl(cp) && !(cp>=0xd800 && cp<=0xdfff) && cp!=0x2028 && cp!=0x2029
                    && cp!=0x061c && cp!=0x200e && cp!=0x200f && !(cp>=0x202a && cp<=0x202e)
                    && !(cp>=0x2066 && cp<=0x2069));
            visible |= !Character.isWhitespace(cp) && !Character.isSpaceChar(cp);
        }
        valid(visible);
    }
    static void valid(boolean ok) throws Fault { if (!ok) throw new Fault("CONTRACT-001"); }
    static void limit(boolean ok) throws Fault { if (!ok) throw new Fault("LIMIT-001"); }
}
