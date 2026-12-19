package org.bedrock2java.e02.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import static org.bedrock2java.inspect.GoldenTools.*;
import static org.bedrock2java.inspect.Inspection.*;

/** Explicit data-only I-CA interchange examples, independent of production witness detection. */
final class R2RoleSamples {
    private static final String BLUE = "blue/manifest.json";
    private static final String RP = "20000000-0000-4000-8000-000000000002";
    private static final String NAME = "Azul & Sur", MODULE = "@minecraft/server", REQUIREMENT = "1.0.0";
    private static final String OPEN = "<!doctype html><html lang=\"es\"><meta charset=\"utf-8\">"
            + "<title>Inspección Bedrock</title><body><pre>";
    private static final String CLOSE = "</pre></body></html>\n";
    private static final ObjectMapper JSON = new ObjectMapper();

    private R2RoleSamples() {}

    enum Field { NAME, MODULE, REQUIREMENT }

    enum Vector {
        F9(false, Field.NAME, BLUE + "/dependencies/9", " · "),
        SM(true, Field.NAME, "MISSING", " · "),
        FE(false, Field.MODULE, "EXTERNAL", " · "),
        NAME_SELECTOR(false, Field.NAME, "UUID " + RP, " · "),
        NAME_VERSION(false, Field.NAME, "versión requerida 1.0.0", " · "),
        NAME_TEXT(true, Field.NAME, "MISSING · Azul & Sur", " │ "),
        NAME_INDEX(false, Field.NAME, BLUE + "/dependencies/0", " ; "),
        REQUIREMENT_LABEL(false, Field.REQUIREMENT, "EXTERNAL", " | "),
        REQUIREMENT_TEXT(false, Field.REQUIREMENT, "Be\u0301ta ; 1.0 + Δ", " / ");

        final boolean solo;
        final Field field;
        final String value, separator;
        Vector(boolean solo, Field field, String value, String separator) {
            this.solo = solo; this.field = field; this.value = value; this.separator = separator;
        }
        int success() { return solo ? 2 : 0; }
    }

    record Sample(View source, Bundle intact, String focus, String suffix) {}

    static Sample make(Vector v) throws Exception {
        var baseView = view(v.solo);
        var base = bundle(v.solo);
        var inv = base.report().inventory();
        var payloads = new TreeMap<>(baseView.files());
        String original = new String(payloads.get(BLUE).data(), StandardCharsets.UTF_8);
        String field = switch (v.field) {
            case NAME -> NAME; case MODULE -> MODULE; case REQUIREMENT -> REQUIREMENT;
        };
        // Keep every original byte apart from this one complete JSON string literal.
        String amended = once(original, JSON.writeValueAsString(field), JSON.writeValueAsString(v.value));
        byte[] bytes = amended.getBytes(StandardCharsets.UTF_8);
        payloads.put(BLUE, new Payload(bytes));
        var entries = new ArrayList<>(inv.files());
        var previous = entries.getFirst();
        if (!BLUE.equals(previous.path())) throw new AssertionError("Frozen fixture manifest order changed");
        var sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        entries.set(0, new Entry(BLUE, bytes.length, sha, previous.family(), previous.definitions()));
        var packs = new ArrayList<>(inv.packs());
        var p = packs.getFirst();
        String name = v.field == Field.NAME ? v.value : NAME;
        String module = v.field == Field.MODULE ? v.value : MODULE;
        String requirement = v.field == Field.REQUIREMENT ? v.value : REQUIREMENT;
        packs.set(0, new Pack(BLUE, name, p.uuid(), p.version(), p.modules(),
                List.of(p.dependencies().getFirst(), new Need("", null, module, requirement))));
        var expected = new Inventory(inv.schema(), inv.layout(), packs, entries);
        var issues = v.solo ? List.of(new Issue("DEP-MISSING", BLUE, "/dependencies/0",
                "«" + name + "» requiere el paquete " + RP
                        + ", versión 1.0.0; no hay un paquete con ese UUID en la entrada.",
                "Incluí el paquete con el UUID de cabecera y la versión indicados y repetí la inspección."))
                : List.<Issue>of();
        var report = new Report(expected, base.report().status(), base.report().edges(), issues);
        return written(v.solo, v.separator, v.field == Field.NAME ? 0 : 1,
                new View(inv.schema(), inv.layout(), payloads), report);
    }

    static Sample written(boolean solo, String sep, int focusIndex, View view, Report report) throws Exception {
        var inv = report.inventory();
        int definitions = inv.files().stream().mapToInt(f -> f.definitions().size()).sum();
        var s = new StringBuilder("Inspección Bedrock · inspect/v1 · DIRECTORY · ").append(report.status())
                .append("\nInventario, no conversión. Paquetes: ").append(inv.packs().size())
                .append(", archivos: ").append(inv.files().size()).append(", definiciones: ").append(definitions)
                .append('\n');
        for (var i : report.issues()) s.append("  ").append(String.join(sep, i.code(), i.source() + i.pointer(),
                i.detail() + " Acción: " + i.remedy())).append('\n');
        String focus = "";
        String suffix = sep + label(Resolution.EXTERNAL);
        int at = 0;
        for (var pack : inv.packs()) {
            s.append("Paquete ").append(String.join(sep, pack.name(), pack.uuid(), version(pack.version()),
                    pack.manifest())).append('\n');
            for (var c : pack.modules()) s.append("Módulo ").append(String.join(sep, c.type(), c.uuid(),
                    version(c.version()))).append('\n');
            for (var n : pack.dependencies()) {
                var edge = report.edges().get(at++);
                String line = String.join(sep, "Dependencia de " + pack.name(),
                        pack.manifest() + "/dependencies/" + edge.index(),
                        n.version() == null ? "módulo " + n.module() : "UUID " + n.uuid(),
                        n.version() == null ? "requisito " + n.requirement() : "versión requerida " + version(n.version()),
                        label(edge.resolution()));
                s.append(line).append('\n');
                if (BLUE.equals(pack.manifest()) && edge.index() == focusIndex) focus = line;
                for (String path : edge.candidates()) {
                    var target = inv.packs().stream().filter(x -> path.equals(x.manifest())).findFirst().orElseThrow();
                    s.append("  Candidato: ").append(String.join(sep, path, target.name(),
                            "versión " + version(target.version()))).append('\n');
                }
            }
        }
        for (var f : inv.files()) {
            s.append("Archivo ").append(String.join(sep, f.path(), f.family().name(), Integer.toString(f.bytes()),
                    f.sha256())).append('\n');
            for (var d : f.definitions()) s.append("Definición ").append(d.id()).append(sep).append(d.pointer()).append('\n');
        }
        s.append("Por familia (archivos/definiciones): ")
                .append(solo ? "MANIFEST 1/0\n" : "MANIFEST 2/0 GEOMETRY 1/2\n");
        if (focus.isEmpty()) throw new AssertionError("No target declaration in fixture");
        return new Sample(view, human(report, JSON.writeValueAsString(report) + "\n", s.toString()), focus, suffix);
    }

    static Bundle human(Report r, String json, String log) {
        String escaped = log.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return new Bundle(r, json, OPEN + escaped + CLOSE, log);
    }

    static String once(String text, String old, String replacement) {
        int i = text.indexOf(old);
        if (i < 0 || text.indexOf(old, i + old.length()) >= 0) throw new AssertionError("Expected unique fixture token");
        return text.substring(0, i) + replacement + text.substring(i + old.length());
    }

    private static String version(Version v) { return v.major() + "." + v.minor() + "." + v.patch(); }
    private static String label(Resolution resolution) {
        return switch (resolution) {
            case MATCH -> "MATCH (coincide)";
            case MISSING -> "MISSING (falta el paquete)";
            case EXTERNAL -> "EXTERNAL (módulo externo, disponibilidad no comprobada)";
            default -> throw new AssertionError("Resolution outside these two frozen examples");
        };
    }
}
