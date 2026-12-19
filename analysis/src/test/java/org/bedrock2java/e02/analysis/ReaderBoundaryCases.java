package org.bedrock2java.e02.analysis;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Synthetic callers for both Gradle and the isolated classpath; no production code or shared oracle here. */
public final class ReaderBoundaryCases {
    private static final String HEADER = "10000000-aaaa-4000-8000-000000000001";
    private static final String MODULE = "20000000-bbbb-4000-8000-000000000002";
    private static final String MANIFEST = """
            {"format_version":2,"header":{"name":"North","uuid":"%s","version":[1,0,0]},
            "modules":[{"type":"data","uuid":"%s","version":[1,0,0]}],
            "dependencies":[{"module_name":"library","version":"beta.2"}]}
            """.formatted(HEADER, MODULE);
    private static final String META = "manifest.json";
    private enum Field { NAME, MODULE, REQUIREMENT, SINGLE, GEOMETRY }

    private ReaderBoundaryCases() {}

    @FunctionalInterface public interface Check { void run(Reader reader) throws Exception; }
    public record Case(String name, Check check) {}

    public static List<Case> cases() {
        var all = new ArrayList<Case>();
        for (boolean nested : List.of(false, true)) {
            for (int length : List.of(64, 65)) {
                String label = nested ? "mcpack" : "directory";
                all.add(new Case(label + "-" + length, r -> component(r, nested, length)));
            }
        }
        for (Field field : Field.values()) {
            for (String scalar : List.of("A", "🍋")) {
                for (int count : List.of(160, 161)) {
                    String kind = scalar.length() == 1 ? "ascii" : "supplementary";
                    all.add(new Case(field + "-" + kind + "-" + count, r -> projection(r, field, scalar, count)));
                }
            }
        }
        controls(all);
        return List.copyOf(all);
    }

    static Payload bytes(String json) { return new Payload(json.getBytes(UTF_8)); }

    public static View pathView(boolean nested, int componentLength, int padding) {
        String name = nested ? "A".repeat(componentLength - ".mcpack".length()) + ".mcpack!" : "A".repeat(componentLength);
        String key = name + "/" + META;
        return new View(SCHEMA, nested ? Layout.MCADDON : Layout.DIRECTORY,
                Map.of(key, bytes(MANIFEST + " ".repeat(padding))));
    }

    private static void component(Reader reader, boolean nested, int length) throws Exception {
        View view = pathView(nested, length, 0);
        if (length == 65) {
            fault(reader, view, "LIMIT-001");
            return;
        }
        String path = view.files().keySet().iterator().next();
        var out = reader.read(view);
        equal(List.of(path), out.packs().stream().map(Pack::manifest).toList());
        equal(List.of(path), out.files().stream().map(Entry::path).toList());
    }

    private static final String ITEM = "items/test.json", GEO = "models/test.json";
    private static String description(String value) { return "{\"description\":{\"identifier\":\"" + value + "\"}}"; }
    private static String geometry(String elements) { return "{\"minecraft:geometry\":[" + elements + "]}"; }
    private static View view(String manifest) {
        return new View(SCHEMA, Layout.MCPACK, Map.of(META, bytes(manifest)));
    }
    private static View with(String path, String contents) {
        return new View(SCHEMA, Layout.MCPACK, Map.of(META, bytes(MANIFEST), path, bytes(contents)));
    }
    private static View project(Field field, String value) {
        return switch (field) {
            case NAME -> view(MANIFEST.replace("North", value));
            case MODULE -> view(MANIFEST.replace("library", value));
            case REQUIREMENT -> view(MANIFEST.replace("beta.2", value));
            case SINGLE -> with(ITEM, "{\"minecraft:item\":" + description(value) + "}");
            case GEOMETRY -> with(GEO, geometry(description("first") + "," + description(value)));
        };
    }

    private static void projection(Reader reader, Field field, String scalar, int count) throws Exception {
        String value = scalar.repeat(count);
        View view = project(field, value);
        if (count == 161) {
            fault(reader, view, "LIMIT-001");
            return;
        }
        var out = reader.read(view);
        var pack = out.packs().getFirst();
        switch (field) {
            case NAME -> equal(value, pack.name());
            case MODULE -> equal(List.of(new Need("", null, value, "beta.2")), pack.dependencies());
            case REQUIREMENT -> equal(List.of(new Need("", null, "library", value)), pack.dependencies());
            case SINGLE -> definition(out, ITEM, Family.ITEM,
                    List.of(new Definition(value, "/minecraft:item/description/identifier")));
            case GEOMETRY -> definition(out, GEO, Family.GEOMETRY,
                    List.of(new Definition("first", "/minecraft:geometry/0/description/identifier"),
                            new Definition(value, "/minecraft:geometry/1/description/identifier")));
        }
    }

    private static void definition(Inventory out, String path, Family family, List<Definition> expected) {
        Entry entry = out.files().stream().filter(e -> e.path().equals(path)).findFirst().orElseThrow();
        equal(family, entry.family());
        equal(expected, entry.definitions());
    }

    private static void controls(List<Case> cases) {
        cases.add(new Case("dot-segment", r -> fault(r,
                new View(SCHEMA, Layout.ZIP, Map.of("../manifest.json", bytes(MANIFEST))), "PATH-001")));
        cases.add(new Case("reserved-file", r -> fault(r, with("member.zip","inert"), "ARCHIVE-001")));
        cases.add(new Case("duplicate-json", r -> fault(r, view(MANIFEST.replace("\"format_version\":2",
                "\"format_version\":2,\"format_version\":2")), "JSON-001")));
        cases.add(new Case("malformed-json", r -> fault(r, view("{"), "JSON-001")));
        cases.add(new Case("required-wrong-type", r -> fault(r, view(MANIFEST.replace("\"North\"", "42")), "PACK-001")));
        cases.add(new Case("own-header", r -> fault(r, view(MANIFEST.replace(MODULE, HEADER)), "PACK-001")));
        cases.add(new Case("invalid-uuid", r -> fault(r, view(MANIFEST.replace(HEADER, "x".repeat(161))), "PACK-001")));
        cases.add(new Case("unsupported-type", r -> fault(r, view(MANIFEST.replace("data", "x".repeat(161))), "PACK-001")));
        for (Field field : Field.values()) {
            cases.add(new Case(field + "-control", r -> fault(r, project(field, "ab\\u0085cd"), "PACK-001")));
        }
        for (boolean missingFirst : List.of(true, false)) {
            String longId = description("🍋".repeat(161));
            String group = missingFirst ? "{}," + longId : longId + ",{}";
            cases.add(new Case("incomplete-" + (missingFirst ? "first" : "last"), r ->
                    definition(r.read(with(GEO, geometry(group))), GEO, Family.OTHER, List.of())));
        }
    }

    private static void fault(Reader reader, View input, String expected) throws Exception {
        try {
            reader.read(input);
        } catch (Fault actual) {
            equal(expected, actual.code());
            return;
        }
        throw new AssertionError("Unexpected inventory instead of " + expected);
    }

    private static void equal(Object expected, Object observed) {
        if (!Objects.equals(expected, observed)) throw new AssertionError("Expected " + expected + "; got " + observed);
    }
}
