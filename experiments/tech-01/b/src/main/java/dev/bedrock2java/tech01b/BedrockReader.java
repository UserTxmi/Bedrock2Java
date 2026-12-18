package dev.bedrock2java.tech01b;

import com.fasterxml.jackson.databind.JsonNode;
import org.bedrock2java.tech01.b.domain.ItemPipeline.PackKey;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Source;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Version;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** Only the frozen v1 file interface is supported. No untrusted POJO binding or numeric coercion. */
final class BedrockReader {
    private static final String BP = "BP/manifest.json";
    private static final String RP = "RP/manifest.json";
    private static final String ATLAS = "RP/textures/item_texture.json";
    private static final Pattern UUID_FORM = Pattern.compile(
            "[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}");
    private final InputTree tree;

    BedrockReader(InputTree tree) { this.tree = tree; }

    private record Manifest(PackKey header, List<PackKey> dependencies) {}

    private JsonNode document(String path) throws IOException {
        byte[] raw = tree.read(path, JsonPolicy.MAX_BYTES);
        try { return JsonPolicy.object(raw); }
        catch (IOException err) { throw new Failure("JSON-001", path, err.getMessage()); }
    }

    private static void require(boolean condition, String code, String source, String reason) throws Failure {
        if (!condition) throw new Failure(code, source, reason);
    }

    private static String text(JsonNode node, String code, String source) throws Failure {
        require(node.isTextual() && !node.textValue().isBlank(), code, source, "Expected a nonblank JSON string");
        return node.textValue();
    }

    private static int integer(JsonNode n, String code, String source) throws Failure {
        require(n.isIntegralNumber() && n.canConvertToInt(), code, source, "Expected a JSON integer in range");
        return n.intValue();
    }

    private static Version version(JsonNode node, String file) throws Failure {
        require(node.isArray() && node.size() == 3, "MANIFEST-001", file, "Expected a three-part version");
        int[] v = new int[3];
        for (int i = 0; i < v.length; i++) {
            v[i] = integer(node.path(i), "MANIFEST-001", file);
            require(v[i] >= 0, "MANIFEST-001", file, "Expected nonnegative version component");
        }
        return new Version(v[0], v[1], v[2]);
    }

    private static PackKey key(JsonNode node, String file) throws Failure {
        String spelling = text(node.path("uuid"), "MANIFEST-001", file);
        require(UUID_FORM.matcher(spelling).matches(), "MANIFEST-001", file, "Expected a full UUID");
        return new PackKey(UUID.fromString(spelling), version(node.path("version"), file));
    }

    private Manifest manifest(String file, String kind) throws IOException {
        var doc = document(file);
        require(integer(doc.path("format_version"), "MANIFEST-001", file) == 2,
                "MANIFEST-001", file, "Only manifest format 2 is supported in this trial");
        var header = key(doc.path("header"), file);
        var modules = doc.path("modules");
        require(modules.isArray() && modules.size() == 1, "MANIFEST-001", file, "Expected a single module");
        var module = modules.path(0);
        require(kind.equals(text(module.path("type"), "MANIFEST-001", file)),
                "MANIFEST-001", file, "Unexpected module role");
        require(!header.uuid().equals(key(module, file).uuid()), "MANIFEST-001", file, "Module UUID aliases header");
        var deps = doc.path("dependencies");
        List<PackKey> keys = new ArrayList<>();
        if (!deps.isMissingNode()) {
            require(deps.isArray() && deps.size() <= 1, "MANIFEST-001", file, "Unsupported dependency list");
            for (var dependency : deps) keys.add(key(dependency, file));
        }
        if (kind.equals("resources")) {
            require(keys.isEmpty(), "MANIFEST-001", file, "Resource pack has unsupported dependencies");
        }
        return new Manifest(header, keys);
    }

    private Map<String, String> atlas() throws IOException {
        var doc = document(ATLAS);
        require("atlas.items".equals(text(doc.path("texture_name"), "ATLAS-001", ATLAS)),
                "ATLAS-001", ATLAS, "Expected item atlas");
        var data = doc.path("texture_data");
        require(data.isObject() && data.size() <= 512, "ATLAS-001", ATLAS, "Invalid or oversized texture map");
        Map<String, String> mappings = new LinkedHashMap<>();
        for (var entry : data.properties()) {
            mappings.put(entry.getKey(), text(entry.getValue().path("textures"), "ATLAS-001", ATLAS));
        }
        return mappings;
    }

    Source source() throws IOException {
        var behavior = manifest(BP, "data");
        var resource = manifest(RP, "resources");
        String file = tree.itemFile();
        var itemDoc = document(file);
        require("1.21.90".equals(text(itemDoc.path("format_version"), "ITEM-001", file)),
                "ITEM-001", file, "Unsupported item format version");
        var item = itemDoc.path("minecraft:item");
        var parts = item.path("components");
        require(parts.isObject() && parts.size() == 3, "ITEM-001", file, "Unsupported item component set");
        return new Source(behavior.header(), resource.header(), behavior.dependencies(), file,
                text(item.path("description").path("identifier"), "ITEM-001", file),
                text(parts.path("minecraft:display_name").path("value"), "ITEM-002", file),
                integer(parts.path("minecraft:max_stack_size"), "ITEM-003", file),
                text(parts.path("minecraft:icon").path("textures").path("default"), "ATLAS-001", file), atlas());
    }
}
