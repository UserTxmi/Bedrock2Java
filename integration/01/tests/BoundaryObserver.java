import java.io.IOException;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.bedrock2java.e01.Ports.*;

/** Test-only pass-through around the installed real port, never a service provider. No classes from the mod are loaded. */
public final class BoundaryObserver {
    private static final HexFormat HEX = HexFormat.of();

    private static <T> T exactlyOne(Class<T> type) {
        var services = ServiceLoader.load(type).stream().toList();
        if (services.size() != 1) throw new IllegalStateException("Ambiguous or absent provider");
        return services.getFirst().get();
    }

    private static String hash(byte[] data) {
        try { return HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(data)); }
        catch (java.security.NoSuchAlgorithmException unavailable) { throw new AssertionError(unavailable); }
    }

    /** Observe only the finite, fresh synthetic output of the trusted production adapter, before A cleans it. */
    private static void generated(Plan plan, Workspace workspace) throws IOException {
        Path project = workspace.root().resolve("project");
        Map<String,String> paths = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(project, 16)) {
            for (Path file : walk.limit(100).toList()) {
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) continue;
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > 4L*1024*1024)
                    throw new IOException("Unexpected project entry");
                paths.put("project/" + project.relativize(file), hash(Files.readAllBytes(file)));
            }
        }
        if (paths.size() != 14) throw new IOException("Unexpected project count");
        StringBuilder ledger = new StringBuilder();
        paths.forEach((path,sha) -> ledger.append(sha).append("  ").append(path).append('\n'));
        String[] id = plan.item().id().split(":", 2);
        Path assets = project.resolve("src/main/resources/assets").resolve(id[0]);
        String pngHash = hash(Files.readAllBytes(assets.resolve("textures/item/" + id[1] + ".png")));
        if (!pngHash.equals(plan.pngSha256())) throw new IOException("Generated icon mismatch");
        checkContents(plan, project, assets, id);
        System.out.println("D137-GENERATED " + paths.size() + " " + hash(ledger.toString().getBytes(StandardCharsets.UTF_8))
                + " " + pngHash + " " + plan.item().stack() + " " + plan.item().id() + " "
                + hash(plan.item().name().getBytes(StandardCharsets.UTF_8)));
        for (var e : paths.entrySet()) System.out.println("D137-PATH " + e.getValue() + " " + e.getKey());
    }

    private static void checkContents(Plan plan, Path project, Path assets, String[] id) throws IOException {
        String pkg = "org/bedrock2java/generated/" + plan.modId();
        String src = Files.readString(project.resolve("src/main/java/"+pkg+"/ConvertedMod.java"));
        String constructed = "Identifier.fromNamespaceAndPath(\"" + id[0] + "\", \"" + id[1] + "\")";
        if (!src.contains(constructed) || !src.contains(".stacksTo(" + plan.item().stack() + ")"))
            throw new IOException("Identifier or stack not present in generated source");
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        var lang = json.readTree(Files.readAllBytes(assets.resolve("lang/en_us.json")));
        var item = json.readTree(Files.readAllBytes(assets.resolve("items/"+id[1]+".json")));
        var model = json.readTree(Files.readAllBytes(assets.resolve("models/item/"+id[1]+".json")));
        var meta = json.readTree(Files.readAllBytes(project.resolve("src/main/resources/fabric.mod.json")));
        String ref = id[0]+":item/"+id[1];
        if (lang.size()!=1 || !plan.item().name().equals(lang.path("item."+id[0]+"."+id[1]).asText())
                || !ref.equals(item.at("/model/model").asText()) || !"minecraft:model".equals(item.at("/model/type").asText())
                || !ref.equals(model.at("/textures/layer0").asText()) || !"minecraft:item/generated".equals(model.path("parent").asText())
                || !meta.path("id").asText().equals(plan.modId()) || !meta.path("version").asText().equals("0.1.0"))
            throw new IOException("Generated assets or metadata differ from typed input");
        Properties properties = new Properties() {
            @Override public synchronized Object put(Object k, Object v) {
                if (containsKey(k)) throw new IllegalStateException("Duplicate generated property");
                return super.put(k,v);
            }
        };
        try (var reader = Files.newBufferedReader(project.resolve("gradle.properties"))) { properties.load(reader); }
        if (!properties.equals(Map.of("archives_base_name",plan.modId(),"org.gradle.daemon","false",
                "org.gradle.jvmargs","-Xmx1G","org.gradle.java.installations.auto-download","false")))
            throw new IOException("Generated properties differ");
    }

    /** Intentionally invalid typed plan, only at C's boundary. No workspace, cache or input paths supplied to C. */
    private static int invalid(Analyzer analyzer, Backend backend) throws Exception {
        Path root = Path.of("/case/incoming");
        Map<String,Bytes> files = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(root, 6)) {
            for (Path file : walk.limit(33).toList()) {
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) continue;
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file)>65536)
                    throw new IOException("Expected bounded example");
                files.put(root.relativize(file).toString(), new Bytes(Files.readAllBytes(file)));
            }
        }
        if (files.size()!=5 || !(analyzer.analyze(new Snapshot(files), Mode.STRICT) instanceof Ready ready)) return 1;
        Plan p = ready.plan();
        Item bad = new Item(p.item().id(), "§CLima", p.item().stack());
        Plan candidate = new Plan(p.schema(), p.pack(), p.modId(), bad, p.origin(), p.png(), p.pngSha256());
        Result result = backend.build(candidate, null);
        if (!(result instanceof Failed f) || !f.code().equals("PLAN-001") || f.generated()) return 1;
        System.out.println("D137-BOUNDARY PLAN-001 generated=false null-workspace");
        return 0;
    }

    public static void main(String[] args) throws Exception {
        Application app = exactlyOne(Application.class);
        Analyzer analyzer = exactlyOne(Analyzer.class);
        Backend backend = exactlyOne(Backend.class);
        if (args.length == 1 && args[0].equals("invalid-plan")) System.exit(invalid(analyzer,backend));
        AtomicInteger calls = new AtomicInteger(), analyses = new AtomicInteger();
        int rc = app.run(List.of(args), (snapshot, mode) -> {
            analyses.incrementAndGet();
            return analyzer.analyze(snapshot, mode);
        }, (plan, ws) -> {
            calls.incrementAndGet();
            Result result = backend.build(plan, ws);
            if (result instanceof Built || (result instanceof Failed f && f.generated())) generated(plan, ws);
            return result;
        });
        System.out.println("D139-ANALYSES " + analyses.get());
        System.out.println("D137-CALLS " + calls.get());
        System.exit(rc);
    }
}
