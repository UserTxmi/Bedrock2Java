package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Project validated packs and already-resolved edges; never resolve or select a pack a second time. */
final class Diagnostics {
    private Diagnostics() {}

    static Report project(Inventory inventory, List<Edge> edges, Budget budget) throws Fault, InterruptedException {
        budget.check();
        var context = new Context(inventory.packs());
        List<Issue> issues = new ArrayList<>();
        for (Edge edge : edges) {
            budget.check();
            int source = context.index(edge.manifest());
            for (String candidate : edge.candidates()) context.join(source, context.index(candidate));
            Issue issue = edgeIssue(context, inventory.packs(), source, edge);
            if (issue != null) issues.add(issue);
        }
        for (Pack pack : inventory.packs()) {
            budget.check();
            int occurrences = context.headers.get(pack.uuid());
            if (occurrences > 1) issues.add(duplicate(pack, occurrences));
        }
        if (context.groups > 1) issues.add(separate(context, inventory.packs()));
        return new Report(inventory, issues.isEmpty() ? Status.COMPLETE : Status.ISSUES, edges, issues);
    }

    private static Issue edgeIssue(Context context, List<Pack> packs, int source, Edge edge) throws Fault {
        if (edge.resolution() == Resolution.MATCH || edge.resolution() == Resolution.EXTERNAL) return null;
        Pack pack = packs.get(source);
        Need need = pack.dependencies().get(edge.index());
        String pointer = "/dependencies/" + edge.index();
        String expected = "«" + pack.name() + "» requiere el paquete " + need.uuid() + ", versión " + version(need.version());
        return switch (edge.resolution()) {
            case MISSING -> new Issue("DEP-MISSING", pack.manifest(), pointer,
                expected + "; no hay un paquete con ese UUID en la entrada.",
                "Incluí el paquete con el UUID de cabecera y la versión indicados y repetí la inspección.");
            case VERSION -> {
                Pack candidate = packs.get(context.index(edge.candidates().getFirst()));
                yield new Issue("DEP-VERSION", pack.manifest(), pointer,
                    expected + "; el único paquete con ese UUID declara la versión " + version(candidate.version()) + ".",
                    "Usá la versión requerida o revisá la versión declarada en la dependencia de origen.");
            }
            case AMBIGUOUS -> new Issue("DEP-AMBIGUOUS", pack.manifest(), pointer,
                expected + "; " + edge.candidates().size() + " manifiestos declaran ese UUID. No se eligió ninguno.",
                "Compará las rutas y versiones candidatas. Conservá solo el paquete correcto antes de volver a inspeccionar.");
            default -> throw new Fault("CONTRACT-001");
        };
    }

    private static Issue duplicate(Pack pack, int occurrences) {
        return new Issue("PACK-DUPLICATE", pack.manifest(), "/header/uuid",
            "El UUID de cabecera " + pack.uuid() + " de «" + pack.name() + "» aparece en "
                + occurrences + " manifiestos.",
            "Compará los manifiestos con ese UUID; separá las copias y revisá la identidad de cada paquete.");
    }

    private static Issue separate(Context context, List<Pack> packs) throws Fault {
        int first = context.root(0);
        for (int i = 1; i < packs.size(); i++) {
            if (context.root(i) != first) {
                Pack outside = packs.get(i);
                return new Issue("PACK-SEPARATE", outside.manifest(), "/header/uuid",
                    "Hay " + context.groups + " grupos. «" + outside.name()
                        + "» no está conectado con el primer paquete por dependencias UUID declaradas.",
                    "Inspeccioná los grupos por separado o revisá las dependencias si esperabas un conjunto conectado.");
            }
        }
        throw new Fault("CONTRACT-001");
    }

    private static String version(Version v) { return v.major() + "." + v.minor() + "." + v.patch(); }

    /** At most MAX_PACKS vertices; all reported candidates connect their endpoints, not just exact matches. */
    private static final class Context {
        private final Map<String, Integer> manifests = new HashMap<>();
        private final Map<String, Integer> headers = new HashMap<>();
        private final int[] parents;
        private int groups;

        Context(List<Pack> packs) {
            groups = packs.size();
            parents = new int[groups];
            for (int i = 0; i < groups; i++) {
                Pack p = packs.get(i);
                manifests.put(p.manifest(), i);
                headers.merge(p.uuid(), 1, Integer::sum);
                parents[i] = i;
            }
        }

        int index(String manifest) throws Fault {
            Integer i = manifests.get(manifest);
            if (i == null) throw new Fault("CONTRACT-001");
            return i;
        }

        int root(int i) {
            while (parents[i] != i) {
                parents[i] = parents[parents[i]];
                i = parents[i];
            }
            return i;
        }

        void join(int a, int b) {
            a = root(a);
            b = root(b);
            if (a != b) {
                parents[b] = a;
                groups--;
            }
        }
    }
}
