package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import java.util.HashMap;
import java.util.Map;

/** Renders the immutable result, without re-resolving any edge or loading any source content. */
final class ReportRenderer {
    private static final String OPEN = "<!doctype html><html lang=\"es\"><meta charset=\"utf-8\">"
        + "<title>Inspección Bedrock</title><body><pre>";
    private static final String CLOSE = "</pre></body></html>\n";

    static Bundle render(Report report, Budget budget) throws Fault, InterruptedException {
        budget.check();
        String json = ReportJson.encode(report, budget);
        String log = log(report, budget);
        String html = html(log, budget);
        budget.check();
        return new Bundle(report, json, html, log);
    }

    private static String log(Report r, Budget budget) throws Fault, InterruptedException {
        Inventory inv = r.inventory();
        Counts counts = Counts.of(inv, budget);
        BoundedText out = new BoundedText(budget);
        out.append("Inspección Bedrock · " + inv.schema() + " · " + inv.layout() + " · " + r.status() + "\n");
        if (r.status() == Status.COMPLETE) {
            out.append("No se detectaron problemas entre los paquetes declarados. "
                + "Consultá abajo las coincidencias y los módulos externos no comprobados.\n");
        } else {
            out.append("Problemas detectados: " + r.issues().size()
                + ". Revisá las causas y acciones indicadas en cada ubicación:\n");
        }
        out.append("Es un inventario de origen, no una conversión ni una prueba de funcionamiento.\n");
        for (Issue issue : r.issues()) {
            out.append("  " + issue.code() + " · " + issue.source() + issue.pointer()
                + " · " + issue.detail() + " Acción: " + issue.remedy() + "\n");
        }
        out.append("Totales: " + inv.packs().size() + " paquetes, " + inv.files().size() + " archivos, "
            + counts.definitions() + " definiciones y " + r.edges().size() + " dependencias declaradas.\n");
        out.append("Por familia (archivos / definiciones):\n");
        for (Family family : Family.values()) {
            out.append("  " + family + " (" + familyName(family) + "): " + counts.files(family)
                + " / " + counts.definitions(family) + "\n");
        }
        Map<String, Pack> byManifest = new HashMap<>();
        for (Pack pack : inv.packs()) {
            byManifest.put(pack.manifest(), pack);
            out.append("Paquete " + pack.name() + " · UUID " + pack.uuid() + " · versión " + show(pack.version())
                + " · " + pack.manifest() + "\n");
            for (Component module : pack.modules()) {
                out.append("  Módulo " + module.type() + " · UUID " + module.uuid()
                    + " · versión " + show(module.version()) + "\n");
            }
        }
        for (Edge edge : r.edges()) dependency(out, byManifest, edge);
        for (Entry file : inv.files()) {
            out.append("Archivo " + file.path() + " · " + file.family() + " · "
                + file.bytes() + " bytes · SHA-256 " + file.sha256() + "\n");
            for (Definition d : file.definitions()) out.append("  Definición " + d.id() + " · " + d.pointer() + "\n");
        }
        return out.toString();
    }

    private static void dependency(BoundedText out, Map<String, Pack> byManifest, Edge edge)
        throws Fault, InterruptedException {
        Pack source = byManifest.get(edge.manifest());
        Need need = source.dependencies().get(edge.index());
        String selector = need.version() == null ? "módulo " + need.module() + " · requisito " + need.requirement()
            : "UUID " + need.uuid() + " · versión requerida " + show(need.version());
        out.append("Dependencia de " + source.name() + " · " + edge.manifest() + "/dependencies/" + edge.index()
            + " · " + selector + " · " + edge.resolution() + " (" + resolutionName(edge.resolution()) + ")\n");
        for (String path : edge.candidates()) {
            Pack found = byManifest.get(path);
            out.append("  Candidato: " + path + " · " + found.name() + " · versión " + show(found.version()) + "\n");
        }
    }

    private static String show(Version v) { return v.major() + "." + v.minor() + "." + v.patch(); }

    private static String familyName(Family family) {
        return switch (family) {
            case MANIFEST -> "manifiestos";
            case ITEM -> "objetos";
            case ENTITY -> "entidades";
            case CLIENT_ENTITY -> "entidades de cliente";
            case GEOMETRY -> "geometrías";
            case PARTICLE -> "partículas";
            case FUNCTION -> "funciones";
            case SCRIPT -> "scripts";
            case TEXTURE -> "texturas";
            case LANGUAGE -> "traducciones";
            case OTHER -> "otros archivos";
        };
    }

    private static String resolutionName(Resolution resolution) {
        return switch (resolution) {
            case MATCH -> "coincide";
            case MISSING -> "falta el paquete";
            case VERSION -> "la versión no coincide";
            case AMBIGUOUS -> "varios paquetes posibles";
            case EXTERNAL -> "módulo externo, disponibilidad no comprobada";
        };
    }

    /** Single-pass text-node escaping; the markup is fixed and no input forms an attribute. */
    static String html(String log, Budget budget) throws Fault, InterruptedException {
        BoundedText out = new BoundedText(budget);
        out.append(OPEN);
        int run = 0;
        for (int i = 0; i < log.length(); i++) {
            if ((i & 4095) == 0) budget.check();
            String escape = switch (log.charAt(i)) {
                case '&' -> "&amp;";
                case '<' -> "&lt;";
                case '>' -> "&gt;";
                default -> null;
            };
            if (escape != null) {
                out.append(log, run, i);
                out.append(escape);
                run = i + 1;
            }
        }
        out.append(log, run, log.length());
        out.append(CLOSE);
        return out.toString();
    }

    private ReportRenderer() {}
}
