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

/** Synthetic FULL and the R2 interchange renderer. No expectations are inferred from app output. */
final class R3NameSamples {
    private R3NameSamples() {}
    private static final String B = "blue/manifest.json", R = "red/manifest.json";
    private static final String RP = "20000000-0000-4000-8000-000000000002";
    private static final String API = "@minecraft/server", ONE = "1.0.0";
    static final String N1_NAME = B + "/dependencies/1 " + API + " EXTERNAL";
    private static final String STANDARD = " · ";
    private static final ObjectMapper JSON = new ObjectMapper();

    enum Vector {
        N1(N1_NAME, ONE, STANDARD, false, false, false),
        N2("EXTERNAL", ONE, STANDARD, false, false, false),
        DISPLAY_REVERSED(N1_NAME, ONE, " | ", false, true, false),
        HEADER_ONLY(N1_NAME, ONE, " ; ", false, false, true),
        RESOLUTION_HEADER_ONLY("EXTERNAL", ONE, " ∥ ", false, true, true),
        NAME_AFTER_FIELDS(N1_NAME, ONE, " : ", false, false, false),
        INDEX_ONE_FIRST(B + "/dependencies/0 " + API + " EXTERNAL", ONE, STANDARD, true, false, false),
        SOURCE_AND_DISPLAY_REVERSED("MATCH " + RP, ONE, " / ", true, true, false),
        DISTINCT_REQUIREMENT("1.0.0 MATCH", "1.0.0-beta", STANDARD, false, false, false),
        HEADER_ONLY_DIFFERENT("1.0.0-beta " + API + " EXTERNAL", "1.0.0-beta", " │ ", true, false, true),
        LITERAL_COMBINATION("1.0.0 \u00b7 Azul & Sur \u00b7 EXTERNAL", "Be\u0301ta + Δ", "  ◇  ", false, true, false);

        final String name, requirement, sep;
        final boolean reverseSource, reverseDisplay, headerOnly;
        Vector(String name, String requirement, String sep, boolean reverseSource, boolean reverseDisplay,
               boolean headerOnly) {
            this.name = name; this.requirement = requirement; this.sep = sep;
            this.reverseSource = reverseSource; this.reverseDisplay = reverseDisplay; this.headerOnly = headerOnly;
        }
    }

    enum Change { INTACT, OMIT_MATCH_ROW, OMIT_NAMED_ROW, OMIT_NAMED_RESULT }

    record Sample(R2RoleSamples.Sample rendered, String match, String external) {
        Bundle answer(Change change) {
            var intact = rendered.intact();
            if (change == Change.INTACT) return intact;
            String line = change == Change.OMIT_MATCH_ROW ? match : external;
            if (!line.endsWith("\n")) throw new AssertionError("Unique row includes complete LF");
            String replacement = "";
            if (change == Change.OMIT_NAMED_RESULT) {
                String suffix = rendered.suffix() + "\n";
                if (!line.endsWith(suffix)) throw new AssertionError("Unexpected control suffix");
                replacement = line.substring(0, line.length() - suffix.length()) + "\n";
            }
            String log = R2RoleSamples.once(intact.log(), line, replacement);
            return R2RoleSamples.human(intact.report(), intact.json(), log);
        }
    }

    static Sample make(Vector v) throws Exception {
        var baseSource = view(false);
        var oldReport = bundle(false).report();
        var inventory = oldReport.inventory();
        var original = inventory.packs().getFirst();
        var files = new TreeMap<>(baseSource.files());
        String document = new String(files.get(B).data(), StandardCharsets.UTF_8);
        document = R2RoleSamples.once(document, JSON.writeValueAsString(original.name()), JSON.writeValueAsString(v.name));
        var uuidNeed = original.dependencies().getFirst();
        var namedNeed = new Need("", null, API, v.requirement);
        if (!v.requirement.equals(ONE))
            document = R2RoleSamples.once(document, JSON.writeValueAsString(ONE), JSON.writeValueAsString(v.requirement));
        // Only the explicitly reversed-source controls swap array elements; keep the surrounding bytes.
        if (v.reverseSource) {
            String uuid = "{\"uuid\":\"" + RP + "\",\"version\":[1,0,0]}";
            String named = "{\"module_name\":\"" + API + "\",\"version\":" + JSON.writeValueAsString(v.requirement) + "}";
            document = R2RoleSamples.once(document, uuid + ",\n" + named, named + ",\n" + uuid);
        }
        byte[] bytes = document.getBytes(StandardCharsets.UTF_8);
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if ((v == Vector.N1 && (bytes.length != 452 || !hash.equals(
                "c075cd30b8d3ee57c41fffc6dbe0f413c93b9a2b0e63fccbfb0882267b6fa97d")))
                || (v == Vector.N2 && (bytes.length != 400 || !hash.equals(
                "11d99bf356e10281caa612d61efdbce0b93dc020cc18acd647a8125661655bb1"))))
            throw new AssertionError("Independent FULL source size/digest disagrees for " + v);
        files.put(B, new Payload(bytes));
        var entries = new ArrayList<>(inventory.files());
        var first = entries.getFirst();
        entries.set(0, new Entry(B, bytes.length, hash, first.family(), first.definitions()));
        var packs = new ArrayList<>(inventory.packs());
        packs.set(0, new Pack(B, v.name, original.uuid(), original.version(), original.modules(),
                v.reverseSource ? List.of(namedNeed, uuidNeed) : List.of(uuidNeed, namedNeed)));
        var inv = new Inventory(inventory.schema(), inventory.layout(), packs, entries);
        int matchIndex = v.reverseSource ? 1 : 0;
        var match = new Edge(B, matchIndex, Resolution.MATCH, List.of(R));
        var external = new Edge(B, 1 - matchIndex, Resolution.EXTERNAL, List.of());
        var back = oldReport.edges().getLast();
        var report = new Report(inv, oldReport.status(), v.reverseSource ? List.of(external, match, back)
                : List.of(match, external, back), oldReport.issues());
        var source = new View(inv.schema(), inv.layout(), files);
        var raw = R2RoleSamples.written(false, v.sep, matchIndex, source, report);
        String firstRow = raw.focus() + "\n";
        String externalRow = String.join(v.sep, "Dependencia de " + v.name, B + "/dependencies/" + (1 - matchIndex),
                "módulo " + API, "requisito " + v.requirement, "EXTERNAL (módulo externo, disponibilidad no comprobada)") + "\n";
        String candidate = "  Candidato: " + R + v.sep + "Rojo" + v.sep + "versión " + ONE + "\n";
        String log = raw.intact().log();
        if (v.reverseDisplay) {
            String a = firstRow + candidate, b = externalRow;
            log = v.reverseSource ? R2RoleSamples.once(log, b + a, a + b) : R2RoleSamples.once(log, a + b, b + a);
        }
        if (v.headerOnly) {
            String display = "Dependencia de " + v.name + v.sep;
            String one = R2RoleSamples.once(firstRow, display, "Declaración: ");
            String two = R2RoleSamples.once(externalRow, display, "Declaración: ");
            log = R2RoleSamples.once(R2RoleSamples.once(log, firstRow, one), externalRow, two);
            firstRow = one; externalRow = two;
            // The inverse candidate must retain its own source and version but does not have to repeat the name.
            String blueCandidate = "  Candidato: " + B + v.sep + v.name + v.sep + "versión " + ONE + "\n";
            log = R2RoleSamples.once(log, blueCandidate, "  Candidato: " + B + v.sep + "versión " + ONE + "\n");
        } else if (v == Vector.NAME_AFTER_FIELDS) {
            String prefix = "Dependencia de " + v.name + v.sep;
            String one = "Declaración: " + firstRow.substring(prefix.length(), firstRow.length()-1)
                    + v.sep + "solicitada por " + v.name + "\n";
            String two = "Declaración: " + externalRow.substring(prefix.length(), externalRow.length()-1)
                    + v.sep + "solicitada por " + v.name + "\n";
            log = R2RoleSamples.once(R2RoleSamples.once(log, firstRow, one), externalRow, two);
            firstRow = one; externalRow = two;
        }
        return new Sample(new R2RoleSamples.Sample(source, R2RoleSamples.human(report, raw.intact().json(), log),
                firstRow.stripTrailing(), raw.suffix()), firstRow, externalRow);
    }
}
