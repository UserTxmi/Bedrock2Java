package org.bedrock2java.e02.analysis;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Collectors;
import org.bedrock2java.e02.bedrock.Budget;
import org.bedrock2java.inspect.Inspection.Definition;
import org.bedrock2java.inspect.Inspection.Entry;
import org.bedrock2java.inspect.Inspection.Family;
import org.bedrock2java.inspect.Inspection.Fault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class EntryIndexTest {
    private static final String WRAPPER = "k/pack.MCPACK!/z/";
    private static final byte[] OPAQUE = {(byte) 0xff, (byte) 0x80, 0x21};

    private static Entry index(String relative, byte[] bytes, Budget budget) throws Exception {
        Entry e = EntryIndex.read(WRAPPER + relative, relative, bytes, budget);
        assertEquals(WRAPPER + relative, e.path());
        assertEquals(bytes.length, e.bytes());
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)), e.sha256());
        return e;
    }

    private static Entry json(String relative, String source) throws Exception {
        return index(relative, source.getBytes(UTF_8), new Budget());
    }

    private static String object(String id) {
        return "{\"description\":{\"identifier\":\"" + id + "\"}}";
    }

    private static String geometry(String elements) {
        return "{\"minecraft:geometry\":[" + elements + "]}";
    }

    @ParameterizedTest @CsvSource({
        "items/nested/celeste.json,minecraft:item,ITEM",
        "entities/a.json,minecraft:entity,ENTITY",
        "entity/a.json,minecraft:client_entity,CLIENT_ENTITY",
        "particles/p.json,particle_effect,PARTICLE"
    })
    void capturesDefinitionByExactFamilyNotByFilename(String relative, String key, Family family) throws Exception {
        String id = "muestra:espejo_37";
        assertTrue(EntryIndex.definitionJson(relative));
        var e = json(relative, "{\"" + key + "\":" + object(id) + ",\"other\":true}");
        assertEquals(family, e.family());
        assertEquals(List.of(new Definition(id, "/" + key + "/description/identifier")), e.definitions());
    }

    @ParameterizedTest @CsvSource({
        "manifest.json,MANIFEST",
        "functions/deep/quiet.mcfunction,FUNCTION",
        "functions/quiet.mcfunction,FUNCTION",
        "functions/tick.json,OTHER",
        "scripts/s.js,SCRIPT",
        "scripts/deep/s.js,SCRIPT",
        "textures/l.png,TEXTURE",
        "textures/deep/l.png,TEXTURE",
        "texts/s.lang,LANGUAGE",
        "texts/sub/s.lang,LANGUAGE",
        "wrapper/manifest.json,OTHER",
        "nested/items/luz.json,OTHER",
        "ITEMS/luz.json,OTHER",
        "items/luz.JSON,OTHER",
        "texts/bad.png,OTHER",
        "manifest.JSON,OTHER",
        "modelsish/g.json,OTHER"
    })
    void opaqueLeavesNeverParsedExecutedOrReclassified(String relative, Family family) throws Exception {
        assertFalse(EntryIndex.definitionJson(relative));
        var e = index(relative, OPAQUE, new Budget());
        assertEquals(family, e.family());
        assertTrue(e.definitions().isEmpty());
    }

    @Test void geometryPreservesOrderAndRepeatedIdsWithDistinctPointers() throws Exception {
        String[] ids = {"geometry.other", "geometry.original", "geometry.other"};
        String elements = java.util.Arrays.stream(ids).map(EntryIndexTest::object).collect(Collectors.joining(","));
        var entry = json("models/entity/demo.json", geometry(elements));
        assertTrue(EntryIndex.definitionJson("models/entity/demo.json"));
        assertEquals(Family.GEOMETRY, entry.family());
        assertEquals(IntStream.range(0, ids.length).mapToObj(i -> new Definition(ids[i],
                "/minecraft:geometry/" + i + "/description/identifier")).toList(), entry.definitions());
    }

    @ParameterizedTest @ValueSource(strings = {
        "{}", "[]", "null", "{\"minecraft:item\":{\"description\":{\"identifier\":37}}}",
        "{\"minecraft:item\":{\"description\":{\"identifier\":\"  \"}}}",
        "{\"minecraft:entity\":{\"description\":{\"identifier\":\"x:id\"}}}"
    })
    void validButWrongOrIncompleteShapeIsOther(String input) throws Exception {
        var e = json("items/a.json", input);
        assertEquals(Family.OTHER, e.family());
        assertTrue(e.definitions().isEmpty());
    }

    @Test void incompleteGeometryDoesNotReturnSubsetOrChargeDiscardedDefinitions() throws Exception {
        var budget = new Budget();
        budget.definitions(4095);
        var incomplete = geometry(object("geometry.first") + ",{}, " + object("geometry.last")).getBytes(UTF_8);
        var e = index("models/g.json", incomplete, budget);
        assertEquals(Family.OTHER, e.family());
        assertTrue(e.definitions().isEmpty());
        var valid = geometry(object("geometry.retained")).getBytes(UTF_8);
        assertEquals(1, index("models/b.json", valid, budget).definitions().size());
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> index("models/c.json", valid, budget)).code());
    }

    @Test void rejectsAboveTheDistinctDefinitionObservationCeilingNotDistinctIds() throws Exception {
        var budget = new Budget();
        String many = IntStream.range(0, 4096).mapToObj(i -> object("geometry.same")).collect(Collectors.joining(","));
        var e = index("models/g.json", geometry(many).getBytes(UTF_8), budget);
        assertEquals(4096, e.definitions().size());
        assertEquals("/minecraft:geometry/4095/description/identifier", e.definitions().getLast().pointer());
        assertEquals("LIMIT-001", assertThrows(Fault.class,
                () -> index("models/more.json", geometry(object("geometry.same")).getBytes(UTF_8), budget)).code());
    }

    @Test void refusesTooLongProjectedIdRatherThanTruncatingOrInventingOne() throws Exception {
        String id = "x".repeat(160);
        var e = json("models/a.json", geometry(object(id)));
        assertEquals(id, e.definitions().getFirst().id());
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> json("models/a.json",
                geometry(object(id + "x")))).code());
    }

    @Test void refusesUnprojectableControlInDefinition() {
        assertEquals("PACK-001", assertThrows(Fault.class,
                () -> json("entities/a.json", "{\"minecraft:entity\":" + object("x:\\u001f") + "}")).code());
    }

    @Test void duplicateAndMalformedRecognizedJsonAreNotClassifiedAsOther() {
        assertEquals("JSON-001", assertThrows(Fault.class, () -> json("items/x.json", "{\"k\":0,\"k\":1}")).code());
        assertEquals("JSON-001", assertThrows(Fault.class, () -> json("models/g.json", "{")).code());
    }

    @Test void sameDecodedDefinitionWithDifferentSourceBytesHasDifferentFingerprint() throws Exception {
        String source = "{\"minecraft:item\":" + object("synthetic:new") + "}";
        var first = json("items/new.json", source);
        var second = json("items/new.json", " " + source);
        assertEquals(first.definitions(), second.definitions());
        assertNotEquals(first.bytes(), second.bytes());
        assertNotEquals(first.sha256(), second.sha256());
    }

    @Test void syntheticTwoPackFamilyInventoryKeepsEntriesAndDefinitionsDistinct() throws Exception {
        // Shape-only analog of the reference families. No third-party add-on bytes or names.
        var files = new java.util.LinkedHashMap<String, byte[]>();
        files.put("q/manifest.json", OPAQUE);
        files.put("q/entities/glass.json", ("{\"minecraft:entity\":" + object("probe:glass") + "}").getBytes(UTF_8));
        for (int i = 0; i < 3; i++) files.put("q/functions/deep/f" + i + ".mcfunction", OPAQUE);
        files.put("q/functions/tick.json", OPAQUE);
        files.put("p/manifest.json", OPAQUE);
        files.put("p/entity/client.json", ("{\"minecraft:client_entity\":" + object("probe:glass") + "}").getBytes(UTF_8));
        files.put("p/models/mesh.json", geometry(object("geometry.synthetic_mesh")).getBytes(UTF_8));
        files.put("p/particles/effect.json", ("{\"particle_effect\":" + object("probe:spark") + "}").getBytes(UTF_8));
        for (int i = 0; i < 8; i++) files.put("p/texts/example_" + i + ".lang", OPAQUE);
        files.put("p/textures/tiles/square.png", OPAQUE);
        var familyCounts = new java.util.EnumMap<Family, Integer>(Family.class);
        var definitions = new java.util.ArrayList<String>();
        var budget = new Budget();
        int bp = 0;
        for (var member : files.entrySet()) {
            String path = member.getKey();
            if (path.startsWith("q/")) bp++;
            var e = EntryIndex.read(path, path.substring(2), member.getValue(), budget);
            assertEquals(path, e.path());
            assertEquals(member.getValue().length, e.bytes());
            assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(member.getValue())),
                    e.sha256());
            familyCounts.merge(e.family(), 1, Integer::sum);
            for (var definition : e.definitions()) definitions.add(e.family() + ":" + definition.id());
        }
        assertEquals(6, bp);
        assertEquals(13, files.size() - bp);
        assertEquals(java.util.Map.of(Family.MANIFEST, 2, Family.ENTITY, 1, Family.CLIENT_ENTITY, 1,
                Family.GEOMETRY, 1, Family.PARTICLE, 1, Family.FUNCTION, 3, Family.OTHER, 1,
                Family.LANGUAGE, 8, Family.TEXTURE, 1), familyCounts);
        assertEquals(List.of("ENTITY:probe:glass", "CLIENT_ENTITY:probe:glass",
                "GEOMETRY:geometry.synthetic_mesh", "PARTICLE:probe:spark"), definitions);
    }

    @Test void literalSupplementaryScalarsAndInteriorSpacesAreNotRewritten() throws Exception {
        String field = "x Ω " + "🍃".repeat(156);
        var e = json("models/a.json", geometry(object(field)));
        assertEquals(field, e.definitions().getFirst().id());
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> json("models/a.json",
                geometry(object(field + "🍃")))).code());
        assertEquals(Family.OTHER, json("models/a.json", geometry(object("\u00a0"))).family());
    }

    @Test void digestCoversAllChunksNotJustPrefix() throws Exception {
        byte[] data = new byte[4 * 1024 * 1024];
        var e = index("textures/opaque.png", data, new Budget());
        assertEquals(Family.TEXTURE, e.family());
        data[data.length - 1] = 1;
        assertNotEquals(e.sha256(), index("textures/opaque.png", data, new Budget()).sha256());
    }

    @Test void interruptionPrecedesIndexingAndLeavesFlagSet() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> index("texts/test.lang", OPAQUE, new Budget()));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
