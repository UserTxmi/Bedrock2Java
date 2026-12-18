package org.bedrock2java.tech01.b.domain;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Pure, one-item transformation. It has no parser, filesystem, emitter or fixture dependency. */
public final class ItemPipeline {
    private static final String BP = "BP/manifest.json";
    private static final String RP = "RP/manifest.json";
    private static final String ATLAS = "RP/textures/item_texture.json";
    private static final String ROOT = "/minecraft:item";
    private static final String COMPONENTS = ROOT + "/components/";
    private static final Pattern ID = Pattern.compile("[a-z0-9._-]+:[a-z0-9/._-]+");
    // R1 bounds apply to the emitted identifier, not the input file's spelling.
    private static final int MAX_ID_CHARS = 160;
    private static final int MAX_ID_PART = 100;
    private static final int MAX_NAME_POINTS = 256;
    private static final Pattern DEVICE_STEM = Pattern.compile("con|prn|aux|nul|com[1-9]|lpt[1-9]");
    private static final Pattern PATH_PART = Pattern.compile("[a-zA-Z0-9._-]+");

    private ItemPipeline() {}

    public record Version(int major, int minor, int patch) {
        public Version {
            if (major < 0 || minor < 0 || patch < 0) {
                throw new IllegalArgumentException("Version components must be nonnegative");
            }
        }
    }

    public record PackKey(UUID uuid, Version version) {
        public PackKey {
            Objects.requireNonNull(uuid);
            Objects.requireNonNull(version);
        }
    }

    /** Typed decoding result. The parser is responsible for JSON shape, exact integer types and UUID spelling. */
    public record Source(PackKey behavior, PackKey resource, List<PackKey> dependencies, String itemFile,
                         String identifier, String name, int maxStackSize, String iconKey, Map<String, String> atlas) {
        public Source {
            Objects.requireNonNull(behavior);
            Objects.requireNonNull(resource);
            dependencies = List.copyOf(dependencies);
            atlas = Map.copyOf(atlas);
        }
    }

    /** Relative source filename plus JSON Pointer; empty pointer denotes an entire file. */
    public record Origin(String file, String pointer) {}

    /** Semantic item with its trace retained internally, never sent as part of the v1 exchange. */
    public record Ir(String id, String name, int maxStackSize, String sourcePng, Map<String, Origin> origins) {
        public Ir { origins = Map.copyOf(origins); }
    }

    public record PayloadItem(int schema, String id, String name, int maxStackSize, String icon, String sha256) {}

    /** Only item() belongs in the JSON. Bytes are separately emitted unchanged to icon.png. */
    public record Plan(PayloadItem item, byte[] iconBytes) {
        public Plan { iconBytes = iconBytes.clone(); }
        @Override public byte[] iconBytes() { return iconBytes.clone(); }
    }

    public static final class Problem extends Exception {
        private static final long serialVersionUID = 1L;
        private final String code;
        private final String id;
        private final String source;
        private final String pointer;

        private Problem(String code, String id, Origin origin, String message) {
            super(message);
            this.code = code;
            this.id = id;
            this.source = origin.file();
            this.pointer = origin.pointer();
        }
        public String code() { return code; }
        public String id() { return id; }
        public String source() { return source; }
        public String pointer() { return pointer; }
    }

    private static boolean safePath(String path) {
        if (path == null || path.isEmpty()) return false;
        for (String part : path.split("/", -1)) {
            if (!PATH_PART.matcher(part).matches() || part.equals(".") || part.equals("..")) return false;
        }
        return true;
    }

    private static boolean plainText(String value) {
        return value != null && !value.isBlank() && value.codePoints().noneMatch(c ->
                Character.isISOControl(c) || (c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE));
    }

    private static boolean validId(String id) {
        if (id == null || id.length() > MAX_ID_CHARS || !ID.matcher(id).matches()) return false;
        // The pattern above admits only ASCII and exactly one colon; retain empty path segments for rejection.
        for (String component : id.split("[:/]", -1)) {
            if (component.isEmpty() || component.length() > MAX_ID_PART || component.endsWith(".")) return false;
            int dot = component.indexOf('.');
            String stem = dot < 0 ? component : component.substring(0, dot);
            if (DEVICE_STEM.matcher(stem).matches()) return false;
        }
        return true;
    }

    private static boolean validDisplayName(String name) {
        return plainText(name) && name.codePointCount(0, name.length()) <= MAX_NAME_POINTS
                && name.codePoints().noneMatch(cp -> Character.getType(cp) == Character.FORMAT);
    }

    private static void require(boolean ok, String code, Source source, Origin origin, String message)
            throws Problem {
        if (!ok) throw new Problem(code, source.identifier(), origin, message);
    }

    private static String pointerToken(String token) {
        return token.replace("~", "~0").replace("/", "~1");
    }

    private static Origin dependencyOrigin(Source source) throws Problem {
        var matches = source.dependencies().stream()
                .filter(dep -> dep.uuid().equals(source.resource().uuid())).toList();
        var origin = new Origin(BP, "/dependencies");
        require(!source.behavior().uuid().equals(source.resource().uuid())
                        && matches.size() == 1 && matches.get(0).version().equals(source.resource().version()),
                "MANIFEST-001", source, origin, "Require one unambiguous RP UUID and exact version in BP dependencies");
        return new Origin(BP, "/dependencies/" + source.dependencies().indexOf(matches.get(0)));
    }

    public static Ir interpret(Source source) throws Problem {
        Origin dependency = dependencyOrigin(source);
        require(safePath(source.itemFile()) && source.itemFile().startsWith("BP/items/")
                        && source.itemFile().endsWith(".json"),
                "INPUT-001", source, new Origin("BP/items", ""), "Invalid relative item document path");
        var id = new Origin(source.itemFile(), ROOT + "/description/identifier");
        var name = new Origin(source.itemFile(), COMPONENTS + "minecraft:display_name/value");
        var stack = new Origin(source.itemFile(), COMPONENTS + "minecraft:max_stack_size");
        var icon = new Origin(source.itemFile(), COMPONENTS + "minecraft:icon/textures/default");
        require(validId(source.identifier()), "ITEM-001", source, id, "Item ID is outside the experimental portable ID profile");
        require(validDisplayName(source.name()), "ITEM-002", source, name, "Expected a plain nonblank name of at most 256 Unicode code points");
        require(source.maxStackSize() >= 1 && source.maxStackSize() <= 64, "ITEM-003", source, stack,
                "Maximum stack size must be an integer from 1 through 64");
        require(plainText(source.iconKey()), "ATLAS-001", source, icon, "Expected an item icon key");
        var atlas = new Origin(ATLAS, "/texture_data/" + pointerToken(source.iconKey()) + "/textures");
        String path = source.atlas().get(source.iconKey());
        require(path != null, "ATLAS-001", source, atlas, "Missing atlas entry for the selected icon key");
        require(safePath(path) && path.startsWith("textures/"), "PATH-001", source, atlas,
                "Atlas path must name a texture below RP/textures");
        String png = "RP/" + path + (path.endsWith(".png") ? "" : ".png");
        return new Ir(source.identifier(), source.name(), source.maxStackSize(), png,
                Map.of("dependency", dependency, "resource", new Origin(RP, "/header"), "id", id, "name", name,
                        "maxStackSize", stack, "iconKey", icon, "atlas", atlas, "sha256", new Origin(png, "")));
    }

    /** The IO adapter supplies checked, bounded PNG bytes or absence. No expected-output parameter exists. */
    public static Plan plan(Ir ir, Optional<byte[]> checkedPng) throws Problem {
        if (checkedPng.isEmpty()) {
            throw new Problem("TEXTURE-001", ir.id(), new Origin(ir.sourcePng(), ""), "Referenced PNG is missing");
        }
        byte[] bytes = checkedPng.orElseThrow().clone();
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            return new Plan(new PayloadItem(1, ir.id(), ir.name(), ir.maxStackSize(), "icon.png", hash), bytes);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("The required JDK SHA-256 implementation is unavailable", impossible);
        }
    }
}
