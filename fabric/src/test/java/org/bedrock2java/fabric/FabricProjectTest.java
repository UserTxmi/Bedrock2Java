package org.bedrock2java.fabric;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.bedrock2java.e01.Ports.Bytes;
import org.bedrock2java.e01.Ports.Item;
import org.bedrock2java.e01.Ports.Origin;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FabricProjectTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    @TempDir Path temp;

    @Test void threeGoldenPlansEmitPortableIndependentProjects() throws Exception {
        for (String name : List.of("ruby", "azure", "lima")) {
            Plan p = Vectors.plan(name); // no pack access
            verifyTwice(p);
        }
    }

    @Test void stackChangesAndNovelPackDoNotRelyOnGoldenFiles() throws Exception {
        for (String key : List.of("ruby", "lima")) {
            Plan p = Vectors.plan(key);
            verifyTwice(item(p, new Item(p.item().id(), p.item().name(), key.equals("ruby") ? 5 : 3)));
        }
        Plan b = Vectors.plan("azure");
        UUID pack = UUID.fromString("960d35f5-2bac-4683-b69d-8dc371a146b5");
        var varied = new Plan(1, pack, "b2j_" + pack.toString().replace("-", ""),
                new Item("other_pack:teal_leaf", "A \"leaf\" \\ 🍃 <&> café", 64),
                new Origin("BP/items/second.json", "RP/textures/items/green.png", "otherkey"), b.png(), b.pngSha256());
        verifyTwice(varied);
        assertNotEquals(FabricProject.entrypoint(b), FabricProject.entrypoint(varied));
    }

    private void verifyTwice(Plan p) throws Exception {
        var one = Files.createTempDirectory(temp, "first").resolve("project");
        var two = Files.createTempDirectory(temp, "second").resolve("project");
        FabricProject.emit(p, one);
        FabricProject.emit(p, two);
        Map<String, String> first = manifest(one);
        assertEquals(14, first.size());
        assertEquals(first, manifest(two));
        var inventory = new StringBuilder();
        first.forEach((path, hash) -> inventory.append(hash).append("  ").append(path).append('\n'));
        System.out.println("generated=" + p.item().id() + " stack=" + p.item().stack()
                + " files=" + first.size() + " manifest=" + PlanRules.sha256(inventory.toString().getBytes(StandardCharsets.UTF_8)));
        Path res = one.resolve("src/main/resources");
        String[] id = p.item().id().split(":");
        String model = id[0] + ":item/" + id[1];
        Path assets = res.resolve("assets/" + id[0]);
        assertArrayEquals(p.png().data(), Files.readAllBytes(assets.resolve("textures/item/" + id[1] + ".png")));
        assertEquals(p.item().name(), JSON.readTree(assets.resolve("lang/en_us.json").toFile())
                .required("item." + id[0] + "." + id[1]).textValue());
        assertEquals(model, JSON.readTree(assets.resolve("items/" + id[1] + ".json").toFile()).at("/model/model").textValue());
        var shape = JSON.readTree(assets.resolve("models/item/" + id[1] + ".json").toFile());
        assertEquals("minecraft:item/generated", shape.required("parent").textValue());
        assertEquals(model, shape.at("/textures/layer0").textValue());
        var metadata = JSON.readTree(res.resolve("fabric.mod.json").toFile());
        assertEquals(p.modId(), metadata.required("id").textValue());
        assertEquals("0.1.0", metadata.required("version").textValue());
        assertEquals("26.3", metadata.at("/depends/minecraft").textValue());
        assertEquals("0.20.1", metadata.at("/depends/fabricloader").textValue());
        assertEquals("0.169.0+26.3", metadata.at("/depends/fabric-api").textValue());
        String fqn = metadata.at("/entrypoints/main/0").textValue();
        assertEquals("org.bedrock2java.generated." + p.modId() + ".ConvertedMod", fqn);
        String src = Files.readString(one.resolve("src/main/java/" + fqn.replace('.', '/') + ".java"));
        assertTrue(src.contains("Identifier.fromNamespaceAndPath(\"" + id[0] + "\", \"" + id[1] + "\")"));
        assertTrue(src.contains(".stacksTo(" + p.item().stack() + ")"));
        assertTrue(src.contains("Registry.register(BuiltInRegistries.ITEM, key, item)"));
        assertFalse(src.contains(".client"));
        assertEquals("3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98",
                first.get("gradle/wrapper/gradle-wrapper.jar"));
        assertTrue(Files.readString(one.resolve("build.gradle")).contains("version '1.19.6'"));
    }

    private static Map<String, String> manifest(Path root) throws IOException {
        var map = new TreeMap<String, String>();
        try (var stream = Files.walk(root)) {
            for (Path file : stream.filter(Files::isRegularFile).toList()) {
                map.put(root.relativize(file).toString().replace('\\', '/'), PlanRules.sha256(Files.readAllBytes(file)));
            }
        }
        return map;
    }

    @Test void invalidTypedFieldsFailBeforeWriting() throws Exception {
        Plan p = Vectors.plan("lima");
        rejected(null);
        rejected(new Plan(2, p.pack(), p.modId(), p.item(), p.origin(), p.png(), p.pngSha256()));
        rejected(new Plan(1, null, p.modId(), p.item(), p.origin(), p.png(), p.pngSha256()));
        rejected(new Plan(1, new UUID(0, 0), "b2j_" + "0".repeat(32), p.item(), p.origin(), p.png(), p.pngSha256()));
        rejected(new Plan(1, p.pack(), "wrong", p.item(), p.origin(), p.png(), p.pngSha256()));
        rejected(item(p, null));
        for (String id : List.of("minecraft:item", "fabric:test", "java:test", "1name:id", "x:CAP", "x:a/b",
                "a".repeat(49) + ":b", "x:" + "q".repeat(49), "x:y:z", "a:", ":a", "x:.")) {
            rejected(item(p, new Item(id, "ok", 16)));
        }
        for (String name : List.of(" ", "line\nbreak", "a\u200db", "x".repeat(81), new String(new char[] {(char)0xd800}))) {
            rejected(item(p, new Item("ns:key", name, 16)));
        }
        for (int stack : List.of(0, 65)) rejected(item(p, new Item("ns:key", "ok", stack)));
        FabricProject.validate(item(p, new Item("n".repeat(48) + ":" + "k".repeat(48), "🟢".repeat(80), 1)));
        for (var origin : List.of(new Origin("RP/items/x.json", p.origin().iconSource(), "key"),
                new Origin("BP/items/con.json", p.origin().iconSource(), "key"),
                new Origin(p.origin().itemSource(), "RP/textures/items/NUL.png", "key"),
                new Origin(p.origin().itemSource(), p.origin().iconSource(), "not-a-key"))) {
            rejected(new Plan(1, p.pack(), p.modId(), p.item(), origin, p.png(), p.pngSha256()));
        }
        rejected(new Plan(1, p.pack(), p.modId(), p.item(), null, p.png(), p.pngSha256()));
        rejected(new Plan(1, p.pack(), p.modId(), p.item(), p.origin(), null, p.pngSha256()));
        rejected(new Plan(1, p.pack(), p.modId(), p.item(), p.origin(), p.png(), "0".repeat(64)));
        rejected(new Plan(1, p.pack(), p.modId(), p.item(), p.origin(), p.png(), p.pngSha256().toUpperCase()));
    }

    @Test void rejectsBedrockFormatTokensWithoutRemovingOrRewritingThem() throws Exception {
        Plan lima = Vectors.plan("lima");
        // Jackson models decoding of the JSON escape only. The real C boundary receives a typed string.
        String jsonEscaped = JSON.readValue("\"\\u00a7cLima\"", String.class);
        assertEquals("§cLima", jsonEscaped);
        for (String name : List.of(jsonEscaped, "red §4", "A§gB", "§mRedstone", "a§kB", "§lBold",
                "§oItalic", "end§r", "§Lbold§R", "§§c", "§2§lLeaf§r", "§vResin")) {
            rejected(item(lima, new Item(lima.item().id(), name, 12)));
        }
    }

    @Test void preservesUnicodeAndLiteralSectionPunctuation() throws Exception {
        Plan lima = Vectors.plan("lima");
        String label = "§ 2, cafe\u0301 · 日本語 🍃; §Ω; final §";
        verifyTwice(item(lima, new Item(lima.item().id(), label, 12)));
        FabricProject.validate(item(lima, new Item("other:aux", "🍃".repeat(80), 1)));
    }

    @Test void invalidPixelsWithMatchingDigestFailBeforeWriting() throws Exception {
        var valid = Vectors.plan("ruby");
        for (byte[] data : PngSamples.invalid(valid.png().data())) {
            rejected(new Plan(1, valid.pack(), valid.modId(), valid.item(), valid.origin(),
                    new Bytes(data), PlanRules.sha256(data)));
        }
    }

    @Test void separatesValidIdFromWindowsPathCapability() throws Exception {
        Plan p = Vectors.plan("ruby");
        FabricProject.validate(item(p, new Item("other:aux", "safe literal", 1)));
        assertFalse(PlanRules.representableOnWindows("other:aux"));
        assertFalse(PlanRules.representableOnWindows("lpt1:item"));
        assertTrue(PlanRules.representableOnWindows("other:auxiliary"));
    }

    @Test void preservesExistingTargetAndNeverOpensOrigin() throws Exception {
        Plan p = Vectors.plan("ruby");
        Path target = Files.createDirectory(temp.resolve("prior"));
        Files.writeString(target.resolve("marker"), "original");
        assertThrows(IOException.class, () -> FabricProject.emit(p, target));
        assertEquals("original", Files.readString(target.resolve("marker")));
        assertEquals(1, manifest(target).size());
        var alternative = new Plan(1, p.pack(), p.modId(), p.item(),
                new Origin("BP/items/unused.json", "RP/textures/items/absent.png", "ignored"), p.png(), p.pngSha256());
        verifyTwice(alternative);
    }

    private static Plan item(Plan p, Item item) {
        return new Plan(p.schema(), p.pack(), p.modId(), item, p.origin(), p.png(), p.pngSha256());
    }

    private void rejected(Plan p) {
        Path absent = temp.resolve("must-not-exist");
        assertThrows(IllegalArgumentException.class, () -> FabricProject.emit(p, absent));
        assertFalse(Files.exists(absent));
    }
}
