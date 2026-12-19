import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bedrock2java.e02.analysis.ReaderBoundaryCases;

/** Extra synthetic caller only; the Reader is loaded from the actual service registration. */
final class IsolatedExchange {
    private static final String BP = "31000000-0000-4000-8000-000000000001";
    private static final String RP = "42000000-0000-4000-8000-000000000002";
    private static final String DATA = "53000000-0000-4000-8000-000000000003";
    private static final String RES = "64000000-0000-4000-8000-000000000004";
    private static final Version ONE = new Version(1, 0, 0);
    private static final Payload DOUBLE = text("""
            {"minecraft:geometry":[{"description":{"identifier":"geometry.left"}},
                                   {"description":{"identifier":"geometry.right"}}]}
            """);

    private IsolatedExchange() {}
    private static Payload text(String s) { return new Payload(s.getBytes(UTF_8)); }
    private static void check(boolean b, String why) { if (!b) throw new AssertionError(why); }
    private static String prefix(String name, Layout layout) {
        return switch (layout) {
            case MCADDON -> name + ".mcpack!/";
            case DIRECTORY, ZIP -> name + "/";
            case MCPACK -> "";
        };
    }

    private static Payload manifest(boolean blue, int major) {
        String external = blue ? ",{\"module_name\":\"@example/library\",\"version\":\"2.1-beta\"}" : "";
        return text("""
                {"format_version":2,"header":{"name":"%s","uuid":"%s","version":[%d,0,0]},
                 "modules":[{"type":"%s","uuid":"%s","version":[1,0,0]}],
                 "dependencies":[{"uuid":"%s","version":[1,0,0]}%s]}
                """.formatted(blue ? "Jade" : "Dune", blue ? BP : RP, major,
                        blue ? "data" : "resources", blue ? DATA : RES, blue ? RP : BP, external));
    }

    private static void receipt(Reader reader, Layout layout, boolean solo, int redVersion, boolean duplicate)
            throws Exception {
        String bp = prefix("blue", layout) + "manifest.json";
        String red = prefix("red", layout);
        Map<String, Payload> files = new LinkedHashMap<>();
        files.put(bp, manifest(true, 1));
        var paths = new ArrayList<>(List.of(bp));
        if (!solo) {
            paths.add(red + "manifest.json");
            files.put(red + "models/double.json", DOUBLE);
            files.put(red + "manifest.json", manifest(false, redVersion));
            if (duplicate) {
                String rose = prefix("rose", layout) + "manifest.json";
                paths.add(rose);
                files.put(rose, manifest(false, redVersion));
            }
        }
        var inv = reader.read(new View(SCHEMA, layout, files));
        check(inv.schema().equals(SCHEMA) && inv.layout() == layout, "schema/layout");
        check(inv.files().stream().map(Entry::path).toList().equals(files.keySet().stream().sorted().toList()), "files");
        check(inv.packs().stream().map(Pack::manifest).toList().equals(paths), "pack set or order");
        Pack blue = inv.packs().getFirst();
        check(blue.uuid().equals(BP) && blue.modules().equals(List.of(new Component("data", DATA, ONE))), "BP identity");
        check(blue.dependencies().equals(List.of(new Need(RP, ONE, "", ""),
                new Need("", null, "@example/library", "2.1-beta"))), "both declared dependencies");
        if (solo) return;
        for (Pack pack : inv.packs().subList(1, inv.packs().size())) {
            check(pack.uuid().equals(RP) && pack.version().equals(new Version(redVersion, 0, 0)), "RP UUID or version");
            check(pack.modules().equals(List.of(new Component("resources", RES, ONE))), "module is not the header");
        }
        var entry = inv.files().stream().filter(e -> e.family() == Family.GEOMETRY).findFirst().orElseThrow();
        check(entry.definitions().equals(List.of(
                new Definition("geometry.left", "/minecraft:geometry/0/description/identifier"),
                new Definition("geometry.right", "/minecraft:geometry/1/description/identifier"))), "complete geometry");
    }

    private static void measuredPath(Reader reader, boolean nested) throws Exception {
        final int body = 512 * 1024;
        var mx = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        check(mx != null && mx.isThreadAllocatedMemorySupported() && mx.isThreadAllocatedMemoryEnabled(),
                "Unavailable allocation counter; pre-copy probe cannot pass");
        View good = ReaderBoundaryCases.pathView(nested, 64, body);
        View bad = ReaderBoundaryCases.pathView(nested, 65, body);
        reader.read(good);
        try { reader.read(bad); } catch (Fault warmup) { /* measured below */ }
        long a = mx.getCurrentThreadAllocatedBytes();
        reader.read(good);
        long accepted = mx.getCurrentThreadAllocatedBytes() - a;
        a = mx.getCurrentThreadAllocatedBytes();
        try { reader.read(bad); throw new AssertionError("partial receipt at 65"); }
        catch (Fault f) { check(f.code().equals("LIMIT-001"), "wrong pre-copy diagnostic: " + f.code()); }
        long rejected = mx.getCurrentThreadAllocatedBytes() - a;
        check(accepted >= body && rejected < body, "reader-thread allocation does not exclude a whole payload copy");
        System.out.println("PASS pre-copy " + (nested ? "mcpack" : "directory") + " payload-padding=" + body
                + " accept-allocated=" + accepted + " reject-allocated=" + rejected);
    }

    static void run(Reader reader) throws Exception {
        int exchanges = 0;
        for (Layout layout : Layout.values()) {
            receipt(reader, layout, true, 1, false);
            exchanges++;
            if (layout == Layout.MCPACK) continue; // Exactly one root, so no invented two-pack case.
            for (int major : List.of(1, 2)) {
                receipt(reader, layout, false, major, false);
                exchanges++;
            }
            receipt(reader, layout, false, 1, true);
            exchanges++;
        }
        var cases = ReaderBoundaryCases.cases();
        for (var sample : cases) {
            try { sample.check().run(reader); }
            catch (AssertionError mismatch) { throw new AssertionError(sample.name(), mismatch); }
        }
        for (boolean nested : List.of(false, true)) measuredPath(reader, nested);
        Thread.currentThread().interrupt();
        try {
            reader.read(ReaderBoundaryCases.pathView(false, 64, 0));
            throw new AssertionError("Cancellation returned a receipt");
        } catch (InterruptedException expected) {
            // Explicit interruption wins; never clear caller state in production.
        } finally { Thread.interrupted(); }
        System.out.println("PASS " + exchanges + " layout/receipt cases; " + cases.size()
                + " single-fault/boundary controls; 1 cancellation");
    }
}
