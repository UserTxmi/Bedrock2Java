package org.bedrock2java.e01.inspection;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static java.lang.constant.ConstantDescs.CD_Object;
import static java.lang.constant.ConstantDescs.CD_void;
import static org.junit.jupiter.api.Assertions.*;

/** Independent archive controls. No C1 generator, C2 process, game code, game JAR or class loading. */
final class ProductionJarInspectorTest {
    @TempDir Path scratch;
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(com.fasterxml.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);

    @ParameterizedTest
    @ValueSource(strings = {"ruby", "azure", "lima"})
    void acceptsSyntheticProductionShape(String key) throws Exception {
        Plan p = Vectors.plan(key);
        Path output = scratch.resolve(p.modId() + "-0.1.0.jar");
        Files.write(output, zip(entries(p)));
        ProductionJarInspector.inspect(output, p);
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "duplicate-path", "dev", "sources", "renamed-source", "different-class",
            "missing-method", "wrong-version", "mod-id", "entrypoint", "icon", "model", "definition", "lang",
            "target", "metadata-key", "trailing-json", "duplicate-json", "external-path", "nested-jar", "source",
            "entry-budget", "wire-budget", "truncated", "trailing-archive", "bad-bytecode", "manifest-classpath"})
    void rejectsMismatchWithoutExtractingOrLoading(String change) throws Exception {
        Plan p = Vectors.plan("ruby");
        Map<String, byte[]> files = entries(p);
        String main = main(p), cls = main.replace('.', '/') + ".class";
        String item = "assets/b2j_test/items/ruby.json", mod = "fabric.mod.json";
        String filename = p.modId() + "-0.1.0.jar";
        switch (change) {
            case "missing" -> files.remove(item);
            case "duplicate-path" -> files.put("xabric.mod.json", files.get(mod));
            case "dev" -> filename = filename.replace(".jar", "-dev.jar");
            case "sources" -> filename = filename.replace(".jar", "-sources.jar");
            case "renamed-source" -> { files.remove(cls); files.put("ConvertedMod.java", new byte[0]); }
            case "different-class" -> files.put(cls, classBytes(main + "Different", true));
            case "missing-method" -> files.put(cls, classBytes(main, false));
            case "wrong-version" -> files.get(cls)[7] = 65;
            case "mod-id" -> files.put(mod, string(files.get(mod)).replace(p.modId(), "not_the_plan").getBytes(StandardCharsets.UTF_8));
            case "entrypoint" -> files.put(mod, string(files.get(mod)).replace(main, "unrelated.Main").getBytes(StandardCharsets.UTF_8));
            case "icon" -> files.put("assets/b2j_test/textures/item/ruby.png", Vectors.plan("azure").png().data());
            case "definition" -> files.put(item, encoded(Map.of("model", "b2j_test:item/no")));
            case "model" -> files.put("assets/b2j_test/models/item/ruby.json", encoded(Map.of("textures", Map.of())));
            case "lang" -> files.put("assets/b2j_test/lang/en_us.json", encoded(Map.of("item.b2j_test.ruby", "other")));
            case "target" -> files.put(mod, string(files.get(mod)).replace("0.169.0+26.3", "*").getBytes(StandardCharsets.UTF_8));
            case "metadata-key" -> files.put(mod, ("{\"jars\":[]," + string(files.get(mod)).substring(1)).getBytes(StandardCharsets.UTF_8));
            case "trailing-json" -> files.put(mod, (string(files.get(mod)) + "{}").getBytes(StandardCharsets.UTF_8));
            case "duplicate-json" -> files.put(mod, ("{\"schemaVersion\":1," + string(files.get(mod)).substring(1)).getBytes(StandardCharsets.UTF_8));
            case "external-path" -> files.put("../outside-control.txt", new byte[0]);
            case "nested-jar" -> files.put("META-INF/jars/unused.jar", new byte[0]);
            case "source" -> files.put("example.java", new byte[0]);
            case "entry-budget" -> files.put(item, new byte[128 * 1024 + 1]);
            case "manifest-classpath" -> files.put("META-INF/MANIFEST.MF",
                    "Manifest-Version: 1.0\r\nClass-Path: other.jar\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            case "bad-bytecode" -> files.put(cls, new byte[]{0, 0, 0, 0});
            default -> { /* Wire-only cases applied after packaging. */ }
        }
        byte[] wire = zip(files);
        if (change.equals("duplicate-path")) replaceAscii(wire, "xabric.mod.json", "fabric.mod.json");
        if (change.equals("wire-budget")) wire = Arrays.copyOf(wire, BoundedArchive.MAX_WIRE + 1);
        if (change.equals("truncated")) wire = Arrays.copyOf(wire, wire.length - 3);
        if (change.equals("trailing-archive")) wire = Arrays.copyOf(wire, wire.length + 1);
        Path out = Files.write(scratch.resolve(filename), wire);
        IOException ex = assertThrows(IOException.class, () -> ProductionJarInspector.inspect(out, p));
        assertTrue(ex.getMessage().startsWith("JAR-001"));
        try (var children = Files.list(scratch)) { assertEquals(1, children.count()); }
    }

    @Test void excludesLinkedJar() throws Exception {
        Plan p = Vectors.plan("lima");
        Path source = Files.write(scratch.resolve("synthetic.jar"), zip(entries(p)));
        Path link = Files.createSymbolicLink(scratch.resolve(p.modId() + "-0.1.0.jar"), source);
        assertTrue(assertThrows(IOException.class, () -> ProductionJarInspector.inspect(link, p))
                .getMessage().startsWith("JAR-001"));
    }

    @Test void excludesHardlinkedJar() throws Exception {
        Plan p = Vectors.plan("lima");
        Path source = Files.write(scratch.resolve("synthetic.jar"), zip(entries(p)));
        Path link = Files.createLink(scratch.resolve(p.modId() + "-0.1.0.jar"), source);
        assertTrue(assertThrows(IOException.class, () -> ProductionJarInspector.inspect(link, p))
                .getMessage().startsWith("JAR-001"));
    }

    static Map<String, byte[]> entries(Plan p) throws IOException {
        String[] id = p.item().id().split(":");
        String base = "assets/" + id[0] + "/", tex = id[0] + ":item/" + id[1], main = main(p);
        var values = new LinkedHashMap<String, byte[]>();
        values.put("META-INF/", new byte[0]);
        values.put("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        values.put("fabric.mod.json", encoded(Map.of("schemaVersion", 1, "id", p.modId(), "version", "0.1.0",
                "environment", "*", "entrypoints", Map.of("main", new String[]{main}),
                "depends", Map.of("fabricloader", "0.20.1", "fabric-api", "0.169.0+26.3", "minecraft", "26.3", "java", ">=25"))));
        values.put(base + "items/" + id[1] + ".json", encoded(Map.of("model", Map.of("type", "minecraft:model", "model", tex))));
        values.put(base + "models/item/" + id[1] + ".json", encoded(Map.of("parent", "minecraft:item/generated",
                "textures", Map.of("layer0", tex))));
        values.put(base + "textures/item/" + id[1] + ".png", p.png().data());
        values.put(base + "lang/en_us.json", encoded(Map.of("item." + id[0] + "." + id[1], p.item().name())));
        values.put(main.replace('.', '/') + ".class", classBytes(main, true));
        return values;
    }

    private static String main(Plan p) { return "org.bedrock2java.generated." + p.modId() + ".ConvertedMod"; }
    private static String string(byte[] data) { return new String(data, StandardCharsets.UTF_8); }
    private static byte[] encoded(Object value) throws IOException { return JSON.writeValueAsBytes(value); }

    private static byte[] classBytes(String fqcn, boolean init) {
        var sig = MethodTypeDesc.of(CD_void);
        return ClassFile.of().build(ClassDesc.of(fqcn), builder -> {
            builder.withVersion(ClassFile.JAVA_25_VERSION, 0).withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_SUPER)
                .withInterfaceSymbols(ClassDesc.of("net.fabricmc.api.ModInitializer"))
                .withMethodBody("<init>", sig, ClassFile.ACC_PUBLIC, code -> code.aload(0)
                        .invokespecial(CD_Object, "<init>", sig).return_());
            if (init) builder.withMethodBody("onInitialize", sig, ClassFile.ACC_PUBLIC, code -> code.return_());
        });
    }

    static byte[] zip(Map<String, byte[]> members) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (var entry : members.entrySet()) {
                var member = new ZipEntry(entry.getKey());
                member.setTimeLocal(java.time.LocalDateTime.of(2000, 1, 1, 0, 0));
                zip.putNextEntry(member);
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    /** ZipOutputStream itself refuses duplicate names. Create an inert duplicate index entry in memory only. */
    private static void replaceAscii(byte[] wire, String from, String to) {
        var a = from.getBytes(StandardCharsets.US_ASCII);
        var b = to.getBytes(StandardCharsets.US_ASCII);
        int replaced = 0;
        for (int i = 0; i <= wire.length - a.length; i++) {
            if (Arrays.equals(wire, i, i + a.length, a, 0, a.length)) {
                System.arraycopy(b, 0, wire, i, b.length); replaced++;
            }
        }
        assertEquals(2, replaced);
    }
}
