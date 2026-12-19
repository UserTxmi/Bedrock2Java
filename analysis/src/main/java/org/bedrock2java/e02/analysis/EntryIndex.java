package org.bedrock2java.e02.analysis;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.bedrock2java.e02.bedrock.Budget;
import org.bedrock2java.e02.bedrock.InspectJson;
import org.bedrock2java.e02.bedrock.InspectJson.Value;
import org.bedrock2java.inspect.Inspection.Definition;
import org.bedrock2java.inspect.Inspection.Entry;
import org.bedrock2java.inspect.Inspection.Family;
import org.bedrock2java.inspect.Inspection.Fault;

/** Index one already-admitted leaf. Virtual path and original bytes are evidence, not host locations. */
final class EntryIndex {
    private EntryIndex() {}

    private enum Kind {
        ITEM("items/", ".json", Family.ITEM, "minecraft:item"),
        ENTITY("entities/", ".json", Family.ENTITY, "minecraft:entity"),
        CLIENT_ENTITY("entity/", ".json", Family.CLIENT_ENTITY, "minecraft:client_entity"),
        PARTICLE("particles/", ".json", Family.PARTICLE, "particle_effect"),
        GEOMETRY("models/", ".json", Family.GEOMETRY, "minecraft:geometry"),
        FUNCTION("functions/", ".mcfunction", Family.FUNCTION, null),
        SCRIPT("scripts/", ".js", Family.SCRIPT, null),
        TEXTURE("textures/", ".png", Family.TEXTURE, null),
        LANGUAGE("texts/", ".lang", Family.LANGUAGE, null);

        final String prefix;
        final String suffix;
        final Family family;
        final String node;

        Kind(String prefix, String suffix, Family family, String node) {
            this.prefix = prefix;
            this.suffix = suffix;
            this.family = family;
            this.node = node;
        }
    }

    private static Kind kind(String relative) {
        for (Kind kind : Kind.values()) {
            if (relative.startsWith(kind.prefix) && relative.endsWith(kind.suffix)) return kind;
        }
        return null;
    }

    static boolean definitionJson(String relative) {
        Kind kind = kind(relative);
        return kind != null && kind.node != null;
    }

    static Entry read(String path, String relative, byte[] bytes, Budget budget)
            throws Fault, InterruptedException {
        budget.check();
        Kind kind = kind(relative);
        Family family = relative.equals("manifest.json") ? Family.MANIFEST
                : kind == null ? Family.OTHER : kind.family;
        List<Definition> definitions = List.of();
        if (kind != null && kind.node != null) {
            Value root = InspectJson.parse(bytes, budget);
            Value node = root.field(kind.node);
            definitions = kind == Kind.GEOMETRY ? geometry(node, budget) : single(kind, node, budget);
            if (definitions.isEmpty()) family = Family.OTHER;
        }
        return new Entry(path, bytes.length, digest(bytes, budget), family, definitions);
    }

    private static String id(Value node) {
        Value description = node == null ? null : node.field("description");
        Value value = description == null ? null : description.field("identifier");
        return value == null ? null : value.text();
    }

    private static boolean missingId(String id) {
        return id == null || id.codePoints().allMatch(cp -> Character.isWhitespace(cp) || Character.isSpaceChar(cp));
    }

    private static void requireProjectable(String id) throws Fault {
        if (!InspectJson.validText(id)) throw new Fault("PACK-001");
    }

    private static List<Definition> single(Kind kind, Value node, Budget budget)
            throws Fault, InterruptedException {
        String id = id(node);
        if (missingId(id)) return List.of();
        requireProjectable(id);
        budget.definitions(1);
        return List.of(new Definition(id, "/" + kind.node + "/description/identifier"));
    }

    private static List<Definition> geometry(Value node, Budget budget) throws Fault, InterruptedException {
        if (node == null || !node.isArray() || node.size() == 0) return List.of();
        // Do not allocate or charge a partial set: a missing identifier makes the entire file OTHER.
        for (int i = 0; i < node.size(); i++) {
            budget.check();
            String id = id(node.element(i));
            if (missingId(id)) return List.of();
        }
        budget.definitions(node.size());
        var definitions = new ArrayList<Definition>(node.size());
        for (int i = 0; i < node.size(); i++) {
            budget.check();
            String id = id(node.element(i));
            requireProjectable(id);
            definitions.add(new Definition(id, "/minecraft:geometry/" + i + "/description/identifier"));
        }
        return definitions;
    }

    private static String digest(byte[] bytes, Budget budget) throws Fault, InterruptedException {
        MessageDigest hash;
        try {
            hash = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 unavailable in the JDK", unavailable);
        }
        for (int offset = 0; offset < bytes.length; offset += 64 * 1024) {
            budget.check();
            hash.update(bytes, offset, Math.min(64 * 1024, bytes.length - offset));
        }
        budget.check();
        return HexFormat.of().formatHex(hash.digest());
    }
}
