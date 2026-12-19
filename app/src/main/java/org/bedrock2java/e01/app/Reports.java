package org.bedrock2java.e01.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import static org.bedrock2java.e01.Ports.*;

/** Three UTF-8 projections of one validated, privacy-filtered model; exclusively writes new files. */
final class Reports {
    private Reports() {}
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> STATUS = Set.of("SUCCESS", "PARTIAL", "REJECTED", "FAILED");
    private static final List<String> VERSIONS = List.of("minecraft", "java", "gradle", "loom", "loader", "fabricApi");

    static void write(Path directory, RunReport r) throws IOException {
        ObjectNode model = model(r);
        String machine = JSON.writerWithDefaultPrettyPrinter().writeValueAsString(model)
                .replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026");
        String page = ReportPage.html(model);
        String log = ReportPage.log(model);
        create(directory, "report.json", machine + "\n");
        create(directory, "report.html", page);
        create(directory, "conversion.log", log);
    }

    private static void create(Path dir, String file, String text) throws IOException {
        Files.writeString(dir.resolve(file), text, StandardCharsets.UTF_8, StandardOpenOption.WRITE,
                StandardOpenOption.CREATE_NEW, LinkOption.NOFOLLOW_LINKS);
    }

    private static ObjectNode model(RunReport r) throws IOException {
        if (r == null || r.status() == null || !STATUS.contains(r.status()) || r.mode() == null ||
                r.findings().size() > 513 || r.hashes().size() > 4096 || r.versions().size() > 32) throw invalid();
        ObjectNode out = JSON.createObjectNode();
        out.put("schema", 1).put("status", r.status()).put("mode", r.mode().name());
        var evidence = out.putArray("evidence");
        for (Evidence e : List.of(Evidence.ANALYZED, Evidence.GENERATED, Evidence.COMPILED)) {
            if (r.evidence().contains(e)) evidence.add(e.name());
        }
        var findings = out.putArray("findings");
        for (Finding f : r.findings()) {
            if (f == null || f.severity() == null || f.fidelity() == null) throw invalid();
            findings.addObject().put("code", ReportPrivacy.findingCode(f)).put("severity", f.severity().name())
                .put("item", ReportPrivacy.item(f.item())).put("source", ReportPrivacy.source(f.source()))
                .put("property", ReportPrivacy.pointer(f.property())).put("fidelity", f.fidelity().name())
                .put("cause", ReportPrivacy.prose(f.cause())).put("impact", ReportPrivacy.prose(f.impact()))
                .put("action", ReportPrivacy.prose(f.action())).put("remedy", ReportPrivacy.prose(f.remedy()));
        }
        ObjectNode versions = out.putObject("versions");
        for (String k : VERSIONS) {
            String v = r.versions().get(k);
            if (v == null) continue;
            if (!v.matches("[0-9][A-Za-z0-9.+_-]{0,79}") || ReportPrivacy.credential(v)) throw invalid();
            versions.put(k, v);
        }
        ObjectNode hashes = out.putObject("hashes");
        for (Map.Entry<String,String> e : new TreeMap<>(r.hashes()).entrySet()) {
            if (!ReportPrivacy.artifact(e.getKey()) || !e.getValue().matches("[0-9a-f]{64}")) throw invalid();
            hashes.put(e.getKey(), e.getValue());
        }
        if (r.jar() == null) out.putNull("jar");
        else {
            if (!ReportPrivacy.artifact(r.jar()) || !r.jar().startsWith("mod/") ||
                    !r.jar().endsWith(".jar") || !hashes.has(r.jar())) throw invalid();
            out.put("jar", r.jar());
        }
        out.put("offline", r.offline());
        if (r.code() != null && !r.code().isEmpty()) {
            String code = ReportPrivacy.code(r.code());
            out.put("code", code);
            out.put("guidance", ReportPage.advice(code, r.phase() == null ? "" : r.phase().name(), r.offline()));
        }
        if (r.phase() != null) out.put("phase", r.phase().name());
        String command = "bedrock2java convert --input DIR_ENTRADA --output DESTINO_NUEVO --mode "
                + r.mode().name().toLowerCase(Locale.ROOT) + (r.offline() ? " --offline" : "");
        out.put("command", command);
        return out;
    }

    private static IOException invalid() { return new IOException("REPORT-001"); }
}
