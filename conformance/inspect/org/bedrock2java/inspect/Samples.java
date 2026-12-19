package org.bedrock2java.inspect;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Synthetic examples and explicit expected values only. No real add-on or implementation lookup. */
final class Samples {
    static final String BP = "10000000-0000-4000-8000-000000000001";
    static final String RP = "20000000-0000-4000-8000-000000000002";
    static final String DATA = "30000000-0000-4000-8000-000000000003";
    static final String RES = "40000000-0000-4000-8000-000000000004";
    static final Version ONE = new Version(1, 0, 0);
    static final String B = "blue/manifest.json", R = "red/manifest.json";
    static final String G = "red/models/entity/double.geo.json";
    static final String POINTER = "/dependencies/0";
    static final String OPEN = "<!doctype html><html lang=\"es\"><meta charset=\"utf-8\">"
        + "<title>Inspección Bedrock</title><body><pre>";
    static final String CLOSE = "</pre></body></html>\n";
    static final ObjectMapper JSON = new ObjectMapper();
    static final Pack BLUE = new Pack(B, "Azul & Sur", BP, ONE, List.of(new Component("data", DATA, ONE)),
        List.of(new Need(RP, ONE, "", ""), new Need("", null, "@minecraft/server", "1.0.0")));
    static final Pack RED = new Pack(R, "Rojo", RP, ONE, List.of(new Component("resources", RES, ONE)),
        List.of(new Need(BP, ONE, "", "")));
    static final Payload BLUE_BYTES = text("""
        {"format_version":2,"header":{"name":"Azul & Sur","description":"Prueba","uuid":"%s",
        "version":[1,0,0],"min_engine_version":[1,20,60]},"modules":[{"type":"data","uuid":"%s",
        "version":[1,0,0]}],"dependencies":[{"uuid":"%s","version":[1,0,0]},
        {"module_name":"@minecraft/server","version":"1.0.0"}]}
        """.formatted(BP, DATA, RP));
    static final Payload RED_BYTES = text("""
        {"format_version":2,"header":{"name":"Rojo","description":"Prueba","uuid":"%s",
        "version":[1,0,0],"min_engine_version":[1,20,60]},"modules":[{"type":"resources","uuid":"%s",
        "version":[1,0,0]}],"dependencies":[{"uuid":"%s","version":[1,0,0]}]}
        """.formatted(RP, RES, BP));
    static final Payload MODEL = text("""
        {"format_version":"1.12.0","minecraft:geometry":[
        {"description":{"identifier":"geometry.one"}},{"description":{"identifier":"geometry.two"}}]}
        """);
    static final View FULL = new View(SCHEMA, Layout.DIRECTORY, Map.of(B, BLUE_BYTES, R, RED_BYTES, G, MODEL));
    static final View SOLO = new View(SCHEMA, Layout.DIRECTORY, Map.of(B, BLUE_BYTES));
    static final View UNSAFE = new View(SCHEMA, Layout.DIRECTORY, Map.of("../manifest.json", BLUE_BYTES));
    static final List<Definition> IDS = List.of(
        new Definition("geometry.one", "/minecraft:geometry/0/description/identifier"),
        new Definition("geometry.two", "/minecraft:geometry/1/description/identifier"));
    static final Edge EXTERNAL = new Edge(B, 1, Resolution.EXTERNAL, List.of());
    static final Edge BACK = new Edge(R, 0, Resolution.MATCH, List.of(B));

    static Payload text(String s) { return new Payload(s.getBytes(UTF_8)); }
    static Entry file(String path, Payload p, Family family, List<Definition> definitions) throws Exception {
        var sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(p.data()));
        return new Entry(path, p.size(), sha, family, definitions);
    }
    static Inventory inventory(boolean solo) throws Exception {
        var blue = file(B, BLUE_BYTES, Family.MANIFEST, List.of());
        if (solo) return new Inventory(SCHEMA, Layout.DIRECTORY, List.of(BLUE), List.of(blue));
        return new Inventory(SCHEMA, Layout.DIRECTORY, List.of(BLUE, RED), List.of(blue,
            file(R, RED_BYTES, Family.MANIFEST, List.of()), file(G, MODEL, Family.GEOMETRY, IDS)));
    }
    static List<Edge> edges(boolean solo) {
        if (solo) return List.of(new Edge(B, 0, Resolution.MISSING, List.of()), EXTERNAL);
        return List.of(new Edge(B, 0, Resolution.MATCH, List.of(R)), EXTERNAL, BACK);
    }
    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
    static Bundle golden(boolean solo) throws Exception {
        var inv = inventory(solo);
        var issues = solo ? List.of(new Issue("DEP-MISSING", B, POINTER,
            "Falta el paquete " + RP + " 1.0.0.", "Incluí el paquete requerido.")) : List.<Issue>of();
        var status = solo ? Status.ISSUES : Status.COMPLETE;
        var report = new Report(inv, status, edges(solo), issues);
        String log = "Inspección Bedrock · inspect/v1 · DIRECTORY · " + status + "\n"
            + "Inventario, no conversión. Paquetes: " + inv.packs().size() + ", archivos: " + inv.files().size()
            + ", definiciones: " + (solo ? 0 : 2) + "\n";
        for (var i : issues) log += i.code() + " " + i.source() + i.pointer() + " " + i.detail() + " " + i.remedy() + "\n";
        log += "Paquete Azul & Sur " + BP + " 1.0.0 " + B + "\n"
            + "Módulo data " + DATA + " 1.0.0\n"
            + "Dependencia " + B + POINTER + " " + RP + " 1.0.0 " + (solo ? "MISSING" : "MATCH " + R) + "\n"
            + "Dependencia " + B + "/dependencies/1 @minecraft/server 1.0.0 EXTERNAL\n";
        if (!solo) log += "Paquete Rojo " + RP + " 1.0.0 " + R + "\nMódulo resources " + RES + " 1.0.0\n"
            + "Dependencia " + R + POINTER + " " + BP + " 1.0.0 MATCH " + B + "\n";
        for (var file : inv.files()) {
            log += "Archivo " + file.path() + " " + file.family() + " " + file.bytes() + " " + file.sha256() + "\n";
            for (var d : file.definitions()) log += "Definición " + d.id() + " " + d.pointer() + "\n";
        }
        log += "Por familia (archivos/definiciones): " + (solo ? "MANIFEST 1/0" : "MANIFEST 2/0 GEOMETRY 1/2") + "\n";
        return new Bundle(report, JSON.writeValueAsString(report) + "\n", OPEN + escape(log) + CLOSE, log);
    }
    static byte[] zip(Map<String, Payload> files) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var z = new ZipOutputStream(bytes)) {
            for (var e : new TreeMap<>(files).entrySet()) {
                var entry = new ZipEntry(e.getKey());
                entry.setTimeLocal(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
                z.putNextEntry(entry);
                z.write(e.getValue().data());
                z.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
