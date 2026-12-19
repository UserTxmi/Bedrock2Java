package org.bedrock2java.e01.bedrock;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Typed BP/RP headers, module metadata and their one directed dependency. */
public final class ManifestReader {
    private static final String BP = "BP/manifest.json", RP = "RP/manifest.json";
    private static final Set<String> EMPTY = Set.of();
    public record Version(int major, int minor, int patch) implements Comparable<Version> {
        @Override public int compareTo(Version v) {
            int first = Integer.compare(major, v.major);
            if (first != 0) return first;
            int second = Integer.compare(minor, v.minor);
            return second == 0 ? Integer.compare(patch, v.patch) : second;
        }
    }
    public record Ref(UUID uuid, Version version) {}
    public record Pack(String source, String name, String description, Ref header, Version minEngine,
                       String moduleType, Ref module, Ref dependency) {}
    public record Pair(Pack behavior, Pack resource) {}
    private ManifestReader() {}

    public static Pair read(Map<String, byte[]> files) throws InputProblem {
        Pack behavior = pack(files, BP, "data", true), resource = pack(files, RP, "resources", false);
        var ids = new HashSet<UUID>();
        for (Pack p : new Pack[]{behavior, resource}) {
            if (!ids.add(p.header.uuid)) throw fault(p.source, "/header/uuid", "Pack UUID is not unique.");
            if (!ids.add(p.module.uuid)) throw fault(p.source, "/modules/0/uuid", "Module UUID is not unique.");
        }
        if (!behavior.dependency.equals(resource.header)) {
            throw fault(BP, "/dependencies/0", "Dependency must match the resource header UUID and complete version.");
        }
        return new Pair(behavior, resource);
    }

    private static Pack pack(Map<String, byte[]> files, String file, String kind, boolean behavior) throws InputProblem {
        var shape = new JsonShape("PACK-001", file, "");
        if (!files.containsKey(file)) throw shape.invalid("", "Pack manifest is absent.");
        JsonNode n = StrictJson.parse(files.get(file), file);
        shape.object(n, "", behavior ? Set.of("format_version","header","modules","dependencies")
                : Set.of("format_version","header","modules"), EMPTY);
        shape.integer(n.path("format_version"), "/format_version", 2, 2);
        var h = n.path("header");
        shape.object(h, "/header", Set.of("uuid","version","name","description","min_engine_version"), EMPTY);
        var module = one(shape, n.path("modules"), "/modules");
        shape.object(module, "/modules/0", Set.of("uuid","version","type"), EMPTY);
        if (!kind.equals(shape.string(module.path("type"), "/modules/0/type"))) {
            throw shape.unsupported("/modules/0/type", "Unsupported module type for this pack.");
        }
        Version minimum = version(shape, h.path("min_engine_version"), "/header/min_engine_version");
        if (minimum.compareTo(new Version(1,21,90)) > 0) {
            throw shape.invalid("/header/min_engine_version", "Minimum engine exceeds the supported version.");
        }
        Ref dep = null;
        if (behavior) {
            var d = one(shape, n.path("dependencies"), "/dependencies");
            shape.object(d, "/dependencies/0", Set.of("uuid","version"), EMPTY);
            dep = ref(shape, d, "/dependencies/0");
        }
        return new Pack(file, shape.string(h.path("name"), "/header/name"),
                shape.string(h.path("description"), "/header/description"), ref(shape, h, "/header"),
                minimum, kind, ref(shape, module, "/modules/0"), dep);
    }

    private static JsonNode one(JsonShape s, JsonNode n, String p) throws InputProblem {
        if (!n.isArray() || n.size() != 1) throw s.invalid(p, "Exactly one entry is required.");
        return n.get(0);
    }
    private static Ref ref(JsonShape s, JsonNode n, String p) throws InputProblem {
        String text = s.string(n.path("uuid"), p + "/uuid");
        UUID uuid;
        try {
            uuid = UUID.fromString(text);
            if (!uuid.toString().equals(text) || (uuid.getMostSignificantBits() | uuid.getLeastSignificantBits()) == 0) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            throw s.invalid(p + "/uuid", "Expected a canonical lowercase non-nil UUID.");
        }
        return new Ref(uuid, version(s, n.path("version"), p + "/version"));
    }
    private static Version version(JsonShape s, JsonNode n, String p) throws InputProblem {
        if (!n.isArray() || n.size()!=3) throw s.invalid(p, "Expected a version triple.");
        return new Version(s.integer(n.get(0),p+"/0",0,65535), s.integer(n.get(1),p+"/1",0,65535),
                s.integer(n.get(2),p+"/2",0,65535));
    }
    private static InputProblem fault(String file, String p, String reason) {
        return new InputProblem("PACK-001", "", file, p, reason);
    }
}
