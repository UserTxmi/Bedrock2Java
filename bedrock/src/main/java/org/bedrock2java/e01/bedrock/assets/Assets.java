package org.bedrock2java.e01.bedrock.assets;

import com.fasterxml.jackson.databind.JsonNode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports.Bytes;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.InputProblem;
import org.bedrock2java.e01.bedrock.SourceItem;
import org.bedrock2java.e01.bedrock.StrictJson;

/** Resolves one item atlas against snapshot bytes; never opens paths or normalizes names. */
public final class Assets {
    private static final String ATLAS = "RP/textures/item_texture.json";
    private static final String DATA = "/texture_data";
    private static final String ICON = "/minecraft:item/components/minecraft:icon/textures/default";
    private static final Set<String> ATLAS_FIELDS = Set.of("resource_pack_name", "texture_name", "texture_data");
    private static final Pattern TEXTURE_PATH = Pattern.compile("textures/items/[a-z][a-z0-9_]{0,47}");

    private static final Pattern DOS_STEM = Pattern.compile("con|prn|aux|nul|com[1-9]|lpt[1-9]");

    private Assets() {}

    public static Asset resolve(Map<String, byte[]> files, SourceItem source) throws InputProblem {
        byte[] atlasBytes = files.get(ATLAS);
        if (atlasBytes == null) {
            throw problem("ITEM-001", source, ATLAS, "", "Required atlas is absent.");
        }
        JsonNode atlas = StrictJson.parse(atlasBytes, ATLAS);
        String path = selectPath(atlas, source);
        byte[] bytes = files.get(path);
        if (bytes == null) {
            throw problem("TEXTURE-001", source, path, ICON, "Referenced icon file is absent.");
        }
        for (String candidate : files.keySet()) {
            if (candidate.startsWith("RP/textures/items/") && !candidate.equals(path)) {
                throw problem("UNSUPPORTED-001", source, candidate, "", "Unreferenced asset is outside e01/v1.");
            }
        }
        PngProfile.check(bytes, source.id(), path);
        return new Asset(path, new Bytes(bytes), digest(bytes));
    }

    private static String selectPath(JsonNode atlas, SourceItem source) throws InputProblem {
        fields(atlas, ATLAS_FIELDS, "", source);
        JsonNode packName = atlas.get("resource_pack_name");
        if (!packName.isTextual() || packName.textValue().isBlank()) {
            throw problem("ITEM-001", source, ATLAS, "/resource_pack_name", "Expected a nonblank atlas pack name.");
        }
        JsonNode textureName = atlas.get("texture_name");
        if (!textureName.isTextual()) {
            throw problem("ITEM-001", source, ATLAS, "/texture_name", "Expected an atlas name string.");
        }
        if (!"atlas.items".equals(textureName.textValue())) {
            throw problem("UNSUPPORTED-001", source, ATLAS, "/texture_name", "Only the item atlas is supported.");
        }
        JsonNode data = atlas.get("texture_data");
        if (!data.isObject()) {
            throw problem("ITEM-001", source, ATLAS, DATA, "Expected an atlas entry map.");
        }
        String key = source.iconKey();
        if (!data.has(key)) {
            throw problem("ITEM-001", source, ATLAS, DATA + "/" + key, "The atlas key does not match the item reference.");
        }
        if (data.size() != 1) {
            throw problem("UNSUPPORTED-001", source, ATLAS, DATA, "Only the single referenced entry is supported.");
        }
        String pointer = DATA + "/" + key;
        JsonNode entry = data.get(key);
        fields(entry, Set.of("textures"), pointer, source);
        JsonNode selected = entry.get("textures");
        if (!selected.isTextual() || !TEXTURE_PATH.matcher(selected.textValue()).matches()) {
            throw problem("ITEM-001", source, ATLAS, pointer + "/textures", "Expected a canonical item texture path.");
        }
        String stem = selected.textValue().substring("textures/items/".length());
        if (DOS_STEM.matcher(stem).matches()) {
            throw problem("PATH-001", source, ATLAS, pointer + "/textures", "Reserved filename in the atlas reference.");
        }
        return "RP/" + selected.textValue() + ".png";
    }

    private static void fields(JsonNode node, Set<String> expected, String pointer, SourceItem source)
            throws InputProblem {
        if (!node.isObject()) {
            throw problem("ITEM-001", source, ATLAS, pointer, "Expected an atlas object.");
        }
        for (var field : node.properties()) {
            String name = field.getKey();
            if (!expected.contains(name)) {
                throw problem("UNSUPPORTED-001", source, ATLAS, pointer + "/" + escape(name),
                        "Unsupported atlas property.");
            }
        }
        if (node.size() != expected.size()) {
            String absent = expected.stream().sorted().filter(name -> !node.has(name)).findFirst().orElseThrow();
            throw problem("ITEM-001", source, ATLAS, pointer + "/" + absent, "Required atlas property is absent.");
        }
    }

    private static String escape(String name) {
        return name.replace("~", "~0").replace("/", "~1");
    }

    private static InputProblem problem(String code, SourceItem source, String file, String pointer, String reason) {
        return new InputProblem(code, source.id(), file, pointer, reason);
    }

    private static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Mandatory JDK SHA-256 unavailable.", impossible);
        }
    }
}
