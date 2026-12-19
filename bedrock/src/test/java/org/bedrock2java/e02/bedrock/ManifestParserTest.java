package org.bedrock2java.e02.bedrock;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.bedrock2java.inspect.Inspection.Component;
import org.bedrock2java.inspect.Inspection.Fault;
import org.bedrock2java.inspect.Inspection.Need;
import org.bedrock2java.inspect.Inspection.Pack;
import org.bedrock2java.inspect.Inspection.Version;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class ManifestParserTest {
    private static final String VIRTUAL = "wrap/azure.mcpack!/plain/manifest.json";
    private static final String HEADER_ID = "10000000-0000-0000-0000-000000000000";
    private static final String MODULE_ID = "a2000000-0000-0000-0000-000000000002";
    private static final String OTHER_ID = "e3000000-0000-0000-0000-000000000003";
    private static final String HEADER = """
            {"name":"  Azul & Sur 🍋  ","uuid":"%s","version":[0,65535,2],"ignored":true}""".formatted(HEADER_ID);
    private static final String DATA = module("data", MODULE_ID);
    private static final String SCRIPT = module("script", OTHER_ID);
    private static final String EXTERNAL = """
            {"module_name":"@minecraft/server","version":"2.0.0-beta"}""";
    private static final String DEPENDENCY = """
            {"uuid":"%s","version":[2,0,0]}""".formatted(OTHER_ID);

    @Test
    void preservesOrderAndProjectsDeclaredIdentitiesWithoutResolving() throws Exception {
        Pack pack = read(manifest("2", HEADER, "[" + SCRIPT + "," + DATA + "]",
                "[" + DEPENDENCY + "," + EXTERNAL + "," + EXTERNAL + "]"));
        assertEquals(new Pack(VIRTUAL, "  Azul & Sur 🍋  ", HEADER_ID, new Version(0, 65535, 2),
                List.of(new Component("script", OTHER_ID, new Version(5, 4, 3)),
                        new Component("data", MODULE_ID, new Version(5, 4, 3))),
                List.of(new Need(OTHER_ID, new Version(2, 0, 0), "", ""),
                        new Need("", null, "@minecraft/server", "2.0.0-beta"),
                        new Need("", null, "@minecraft/server", "2.0.0-beta"))), pack);
    }

    @Test
    void exactRpVersionAndUnprojectedFieldsDoNotImplyAnEngineSchema() throws Exception {
        Pack pack = read(manifest("2", HEADER.replace("[0,65535,2]", "[2,0,0]"),
                "[" + module("resources", MODULE_ID) + "]", null));
        assertEquals(new Version(2, 0, 0), pack.version());
        assertEquals(List.of(new Component("resources", MODULE_ID, new Version(5, 4, 3))), pack.modules());
        assertEquals(List.of(), pack.dependencies());
        assertEquals(pack, read(manifest("2", HEADER.replace("[0,65535,2]", "[2,0,0]"),
                "[" + module("resources", MODULE_ID) + "]", "[]")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "2.0", "2e0", "\"2\"", "3", "null", "true", "[]", "{}"})
    void rejectsUnsupportedFormatsWithoutCoercion(String format) {
        assertBad(manifest(format, HEADER, "[" + DATA + "]", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[1,2]", "[1,2,3,4]", "[1,2,65536]", "[-1,2,3]", "[1,2.0,3]", "[1,\"2\",3]",
            "[1,2,true]", "[1,2,1e0]", "[1,2,null]", "[1,2,2147483648]", "\"1.2.3\"", "null", "{}"})
    void requiresExactIntegerTriplesWithoutOverflowOrCoercion(String version) {
        assertBad(manifest("2", HEADER.replace("[0,65535,2]", version), "[" + DATA + "]", null));
        assertBad(manifest("2", HEADER, "[" + DATA.replace("[5,4,3]", version) + "]", null));
        assertBad(manifest("2", HEADER, "[" + DATA + "]", "[" + DEPENDENCY.replace("[2,0,0]", version) + "]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "00000000-0000-0000-0000-000000000000", "A2000000-0000-0000-0000-000000000002",
            "a2-0-0-0-2", " a2000000-0000-0000-0000-000000000002", "{a2000000-0000-0000-0000-000000000002}",
            "z2000000-0000-0000-0000-000000000002"
    })
    void requiresLowercaseCanonicalNonnilUuid(String uuid) {
        assertBad(manifest("2", HEADER.replace(HEADER_ID, uuid), "[" + DATA + "]", null));
        assertBad(manifest("2", HEADER, "[" + DATA.replace(MODULE_ID, uuid) + "]", null));
        assertBad(manifest("2", HEADER, "[" + DATA + "]", "[" + DEPENDENCY.replace(OTHER_ID, uuid) + "]"));
    }

    @Test
    void rejectsMalformedContainersDuplicateAndMixedModules() {
        for (String header : List.of("null", "[]", "true", "{}", "{\"name\":\"valid\"}")) {
            assertBad(manifest("2", header, "[" + DATA + "]", null));
        }
        for (String modules : List.of("null", "[]", "{}", "[null]", "[{}]", "[" + DATA + "," + DATA + "]",
                "[" + DATA + "," + module("resources", OTHER_ID) + "]", "[" + module("world_template", MODULE_ID) + "]",
                "[" + module("data", HEADER_ID) + "]", "[" + DATA.replace("\"data\"", "1") + "]")) {
            assertBad(manifest("2", HEADER, modules, null));
        }
        assertBad("{}");
        assertBad("[]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "true", "{}", "[null]", "[{}]", "[{\"version\":\"2.0.0-beta\"}]",
            "[{\"module_name\":\"@minecraft/server\",\"version\":[2,0,0]}]",
            "[{\"module_name\":\"@minecraft/server\",\"version\":\"\"}]",
            "[{\"module_name\":false,\"version\":\"2.0.0-beta\"}]",
            "[{\"module_name\":\"foo\",\"uuid\":null,\"version\":\"beta\"}]",
            "[{\"module_name\":\"foo\"}]",
            "[{\"uuid\":\"e3000000-0000-0000-0000-000000000003\",\"module_name\":null,\"version\":[2,0,0]}]",
            "[{\"uuid\":\"e3000000-0000-0000-0000-000000000003\",\"version\":\"2.0.0\"}]",
            "[{\"uuid\":\"e3000000-0000-0000-0000-000000000003\",\"module_name\":\"foo\",\"version\":[2,0,0]}]"})
    void rejectsMissingInvalidOrAmbiguousSelectors(String deps) {
        assertBad(manifest("2", HEADER, "[" + DATA + "]", deps));
    }

    @Test
    void enforcesInclusiveProjectionAndCollectionLimits() throws Exception {
        String asTyped = "🍋".repeat(160);
        assertEquals(asTyped, read(manifest("2", HEADER.replace("  Azul & Sur 🍋  ", asTyped),
                "[" + DATA + "]", null)).name());
        assertFault("LIMIT-001", manifest("2", HEADER.replace("  Azul & Sur 🍋  ", asTyped + "🍋"), "[" + DATA + "]", null));
        for (String escaped : List.of("   ", "\\u00A0", "before\\nnext", "before\\u0085next",
                "before\\u2028next", "before\\u2029next", "before\\u061Cnext", "before\\u202Enext",
                "before\\u2066next", "before\\u2069next")) {
            assertBad(manifest("2", HEADER.replace("  Azul & Sur 🍋  ", escaped), "[" + DATA + "]", null));
            assertBad(manifest("2", HEADER, "[" + DATA + "]", "[" + EXTERNAL.replace("@minecraft/server", escaped) + "]"));
            assertBad(manifest("2", HEADER, "[" + DATA + "]", "[" + EXTERNAL.replace("2.0.0-beta", escaped) + "]"));
        }
        assertTrue(InspectJson.validText("👩‍🍳"));
        assertEquals(32, read(manifest("2", HEADER, components(32), null)).modules().size());
        assertEquals(64, read(manifest("2", HEADER, "[" + DATA + "]", needs(64))).dependencies().size());
        assertFault("LIMIT-001", manifest("2", HEADER, components(33), null));
        assertFault("LIMIT-001", manifest("2", HEADER, "[" + DATA + "]", needs(65)));
    }

    @Test
    void strictParsingAppliesInsideUnprojectedFieldsAndSanitizesErrors() {
        assertFault("JSON-001", manifest("2", HEADER.replace("\"ignored\":true", "\"ignored\":{\"x\":0,\"x\":1}"),
                "[" + DATA + "]", null));
        var failure = assertThrows(Fault.class, () -> read(manifest("2", HEADER,
                "[" + DATA.replace("\"data\"", "\"secret-unknown-module\"") + "]", null)));
        assertEquals("PACK-001", failure.code());
        assertEquals("PACK-001", failure.getMessage());
        assertNull(failure.getCause());
    }

    private static String components(int n) {
        return IntStream.rangeClosed(1, n).mapToObj(i -> module("data", "a2000000-0000-0000-0000-%012x".formatted(i)))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static String needs(int n) {
        return IntStream.range(0, n).mapToObj(i -> i % 2 == 0 ? EXTERNAL : DEPENDENCY)
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static String module(String type, String uuid) {
        return "{\"type\":\"%s\",\"uuid\":\"%s\",\"version\":[5,4,3]}".formatted(type, uuid);
    }

    private static String manifest(String format, String header, String modules, String deps) {
        return "{\"format_version\":" + format + ",\"header\":" + header + ",\"modules\":" + modules
                + (deps == null ? "" : ",\"dependencies\":" + deps) + "}";
    }

    private static Pack read(String source) throws Fault, InterruptedException {
        return ManifestParser.read(VIRTUAL, source.getBytes(StandardCharsets.UTF_8), new Budget());
    }

    private static void assertBad(String source) { assertFault("PACK-001", source); }

    private static void assertFault(String code, String source) {
        assertEquals(code, assertThrows(Fault.class, () -> read(source)).code());
    }
}
