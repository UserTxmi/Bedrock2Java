package org.bedrock2java.e01.inspection;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.bedrock2java.e01.Ports.Plan;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.classfile.MethodModel;
import java.lang.constant.ClassDesc;
import java.lang.reflect.AccessFlag;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.jar.Manifest;

/** Static inspection of the one production artifact from the trusted template. Does not load or execute mod code. */
public final class ProductionJarInspector {
    private static final ObjectMapper JSON = new ObjectMapper(JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .streamReadConstraints(StreamReadConstraints.builder()
                    .maxNestingDepth(12).maxStringLength(4096).maxNumberLength(64).build()).build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    // Minecraft 26.3 (D134): the register call's first parameter is precisely this interface.
    // Re-review against the pinned original on a target change (INSPECTION.md). All other types
    // retain platform-resource lookup only. Never consult the inspected archive or application classpath.
    private static final ClassHierarchyResolver TARGET_HIERARCHY = ClassHierarchyResolver
            .of(Set.of(ClassDesc.of("net.minecraft.core.Registry")), Map.of())
            .orElse(ClassHierarchyResolver.ofResourceParsing(ClassLoader.getPlatformClassLoader()));
    private static final ClassFile CLASS_FILE = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(TARGET_HIERARCHY));
    private static final Set<String> META_KEYS = Set.of("schemaVersion", "id", "version", "name", "description",
            "license", "environment", "entrypoints", "depends");
    private static final Set<String> FORBIDDEN_MANIFEST_FIELDS = Set.of("Class-Path", "Main-Class", "Premain-Class",
            "Agent-Class", "Launcher-Agent-Class", "Multi-Release", "Boot-Class-Path");
    public static void inspect(Path jar, Plan validatedPlan) throws IOException {
        try {
            var p = validatedPlan;
            if (!jar.getFileName().toString().equals(p.modId() + "-0.1.0.jar")) throw BoundedArchive.invalid();
            if (!Files.isRegularFile(jar, LinkOption.NOFOLLOW_LINKS)
                    || !Integer.valueOf(1).equals(Files.getAttribute(jar, "unix:nlink", LinkOption.NOFOLLOW_LINKS))
                    || !jar.toAbsolutePath().normalize().equals(jar.toRealPath())) throw BoundedArchive.invalid();
            byte[] wire;
            try (var in = Files.newInputStream(jar, LinkOption.NOFOLLOW_LINKS)) {
                wire = in.readNBytes(BoundedArchive.MAX_WIRE + 1);
            }
            inspectContents(wire, p);
        } catch (IOException | RuntimeException failure) {
            // Do not expose arbitrary ZIP text, source data or private absolute paths in failed receipts.
            throw BoundedArchive.invalid();
        }
    }

    private static void inspectContents(byte[] wire, Plan plan) throws IOException {
        String[] id = plan.item().id().split(":", -1);
        if (id.length != 2) throw BoundedArchive.invalid();
        String ns = id[0], path = id[1], root = "assets/" + ns + "/";
        String item = root + "items/" + path + ".json";
        String model = root + "models/item/" + path + ".json";
        String icon = root + "textures/item/" + path + ".png";
        String lang = root + "lang/en_us.json";
        String main = "org.bedrock2java.generated." + plan.modId() + ".ConvertedMod";
        String cls = main.replace('.', '/') + ".class";
        var required = Set.of("META-INF/MANIFEST.MF", "fabric.mod.json", cls, item, model, icon, lang);
        var files = BoundedArchive.read(wire, required);
        if (!files.keySet().equals(required)) throw BoundedArchive.invalid();
        checkManifest(files.get("META-INF/MANIFEST.MF"));
        checkMetadata(tree(files.get("fabric.mod.json")), plan.modId(), main);
        checkClass(files.get(cls), main);
        String texture = ns + ":item/" + path;
        var definition = JSON.createObjectNode();
        definition.putObject("model").put("type", "minecraft:model").put("model", texture);
        var itemModel = JSON.createObjectNode().put("parent", "minecraft:item/generated");
        itemModel.putObject("textures").put("layer0", texture);
        var labels = JSON.createObjectNode().put("item." + ns + "." + path, plan.item().name());
        byte[] png = files.get(icon);
        if (!definition.equals(tree(files.get(item))) || !itemModel.equals(tree(files.get(model)))
                || !labels.equals(tree(files.get(lang))) || !Arrays.equals(plan.png().data(), png)
                || !plan.pngSha256().equals(HexFormat.of().formatHex(CleanInventory.sha().digest(png)))) {
            throw BoundedArchive.invalid();
        }
    }

    private static JsonNode tree(byte[] bytes) throws IOException {
        if (bytes.length > 16 * 1024) throw BoundedArchive.invalid();
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        return JSON.readTree(text);
    }

    private static void checkManifest(byte[] bytes) throws IOException {
        if (bytes.length > 16 * 1024) throw BoundedArchive.invalid();
        var manifest = new Manifest(new ByteArrayInputStream(bytes));
        var values = manifest.getMainAttributes();
        if (!"1.0".equals(values.getValue("Manifest-Version")) || !manifest.getEntries().isEmpty()) {
            throw BoundedArchive.invalid();
        }
        for (String field : FORBIDDEN_MANIFEST_FIELDS) {
            if (values.getValue(field) != null) throw BoundedArchive.invalid();
        }
    }

    private static void checkMetadata(JsonNode meta, String modId, String main) throws IOException {
        var keys = new HashSet<String>();
        meta.fieldNames().forEachRemaining(keys::add);
        var schema = meta.path("schemaVersion");
        var deps = JSON.createObjectNode().put("minecraft", "26.3").put("java", ">=25")
                .put("fabricloader", "0.20.1").put("fabric-api", "0.169.0+26.3");
        var entry = JSON.createObjectNode();
        entry.putArray("main").add(main);
        if (!meta.isObject() || !META_KEYS.containsAll(keys) || !schema.isIntegralNumber() || !schema.asText().equals("1")
                || !modId.equals(meta.path("id").textValue()) || !"0.1.0".equals(meta.path("version").textValue())
                || !"*".equals(meta.path("environment").textValue()) || !deps.equals(meta.path("depends"))
                || !entry.equals(meta.path("entrypoints"))) throw BoundedArchive.invalid();
    }

    private static void checkClass(byte[] bytes, String expected) throws IOException {
        if (bytes.length > 16 * 1024) throw BoundedArchive.invalid();
        var model = CLASS_FILE.parse(bytes);
        if (model.methods().size() > 16 || model.fields().size() > 32) throw BoundedArchive.invalid();
        if (model.majorVersion() != ClassFile.JAVA_25_VERSION || model.minorVersion() != 0
                || !expected.replace('.', '/').equals(model.thisClass().asInternalName())
                || !model.flags().has(AccessFlag.PUBLIC) || model.flags().has(AccessFlag.ABSTRACT)
                || model.flags().has(AccessFlag.INTERFACE)
                || model.interfaces().stream().noneMatch(i -> i.asInternalName().equals("net/fabricmc/api/ModInitializer"))
                || model.methods().stream().noneMatch(m -> concrete(m, "<init>"))
                || model.methods().stream().noneMatch(m -> concrete(m, "onInitialize"))) throw BoundedArchive.invalid();
        if (!CLASS_FILE.verify(model).isEmpty()) throw BoundedArchive.invalid();
        // Force lazy instruction parsing. Neither check loads the mod or proves runtime/game linkage.
        for (var method : model.methods()) {
            if (method.code().isPresent()) method.code().orElseThrow().forEach(element -> {});
        }
    }

    private static boolean concrete(MethodModel method, String name) {
        return method.methodName().equalsString(name) && method.methodType().equalsString("()V")
                && method.flags().has(AccessFlag.PUBLIC) && !method.flags().has(AccessFlag.STATIC)
                && !method.flags().has(AccessFlag.NATIVE) && !method.flags().has(AccessFlag.ABSTRACT)
                && method.code().isPresent();
    }

    /** Bounded no-follow inventory of controlled output trees. Caller checks the exact expected project/mod set. */
    public static Map<String, String> inventory(Path root) throws IOException {
        try { return CleanInventory.snapshot(root); }
        catch (IOException | RuntimeException failure) { throw BoundedArchive.invalid(); }
    }
    private ProductionJarInspector() {}
}
