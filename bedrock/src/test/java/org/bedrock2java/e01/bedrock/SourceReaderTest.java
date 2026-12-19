package org.bedrock2java.e01.bedrock;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class SourceReaderTest {
    private static final String B = "BP/manifest.json", R = "RP/manifest.json", ITEM = "BP/items/probe.json";
    private static Map<String,byte[]> files() throws Exception {
        var result = new HashMap<String,byte[]>();
        Vectors.input("ruby").files().forEach((path,bytes) -> result.put(path,bytes.data()));
        return result;
    }
    private static byte[] utf8(String text) { return text.getBytes(StandardCharsets.UTF_8); }

    @Test void typedManifestsCarryVersionsIdentityAndSource() throws Exception {
        var docs = SourceReader.documents(files());
        var bp = docs.manifests().behavior();
        assertEquals("data",bp.moduleType());
        assertEquals(B,bp.source());
        assertEquals(new ManifestReader.Version(1,21,90),bp.minEngine());
        assertEquals(docs.manifests().resource().header(),bp.dependency());
        assertEquals(bp.header().uuid(),docs.item().pack());
        assertNull(docs.item().glint());
        assertEquals("b2j_test:ruby",docs.item().id());
    }

    @ParameterizedTest @ValueSource(strings={"[] true","{\"x\":1,\"x\":1}","// comment\n{}","\uFEFF{}",
            "{\"nested\":[{\"x\":1,\"x\":2}]}","{\"x\":\"\\uD800\"}","{\"\\uDC00\":0}","{'x':1}","[0,]","NaN",""})
    void rejectsInvalidJson(String input) {
        assertEquals("JSON-001",assertThrows(InputProblem.class,()->StrictJson.parse(utf8(input),ITEM)).code());
    }

    @Test void strictEncodingDepthAndByteLimits() throws Exception {
        assertEquals("JSON-001",assertThrows(InputProblem.class,()->StrictJson.parse(new byte[]{(byte)0xc0,0},ITEM)).code());
        assertEquals("LIMIT-001",assertThrows(InputProblem.class,()->StrictJson.parse(new byte[65_537],ITEM)).code());
        assertNotNull(StrictJson.parse(utf8("[".repeat(32)+"0"+"]".repeat(32)),ITEM));
        assertEquals("JSON-001",assertThrows(InputProblem.class,()->StrictJson.parse(
                utf8("[".repeat(33)+"0"+"]".repeat(33)),ITEM)).code());
    }

    @ParameterizedTest @CsvSource(delimiter='|', textBlock="""
            BP/manifest.json|0533aae8-2d38-5f47-ba02-b0dd9d1dc070|0533AAE8-2d38-5f47-ba02-b0dd9d1dc070|PACK-001
            BP/manifest.json|0533aae8-2d38-5f47-ba02-b0dd9d1dc070|00000000-0000-0000-0000-000000000000|PACK-001
            RP/manifest.json|5b21648b-79fc-5ee8-ac2b-a4be7543f49b|0533aae8-2d38-5f47-ba02-b0dd9d1dc070|PACK-001
            BP/manifest.json|273173ac-d844-5e44-b939-40cc782d00a5|273173ac-d844-5e44-b939-40cc782d00a6|PACK-001
            RP/manifest.json|90|91|PACK-001
            RP/manifest.json|21|65536|PACK-001
            RP/manifest.json|"resources"|"script"|UNSUPPORTED-001
            BP/items/probe.json|1.21.90|1.21.91|ITEM-001
            BP/items/probe.json|b2j_test:ruby|minecraft:ruby|ITEM-001
            BP/items/probe.json|b2j_test:ruby|Fabric:ruby|ITEM-001
            BP/items/probe.json|Test Ruby|Test\\u200dRuby|ITEM-001
            BP/items/probe.json|icon_ruby|Icon_Ruby|ITEM-001
            BP/items/probe.json|16|0|ITEM-001
            BP/items/probe.json|16|65|ITEM-001
            BP/items/probe.json|16|true|ITEM-001
            BP/items/probe.json|16|16.0|ITEM-001
            BP/items/probe.json|16|"16"|ITEM-001
            BP/items/probe.json|"minecraft:icon"|"example:unknown"|UNSUPPORTED-001
            """)
    void classifiedSingleFaults(String path,String before,String after,String code) throws Exception {
        var f = files(); var source = new String(f.get(path),StandardCharsets.UTF_8);
        assertTrue(source.contains(before));
        f.put(path,utf8(source.replace(before,after)));
        var error = assertThrows(InputProblem.class,()->SourceReader.read(f));
        assertEquals(code,error.code()); assertFalse(error.source().isBlank()); assertTrue(error.pointer().startsWith("/"));
    }

    @Test void dependencyVersionComparedAsATriple() throws Exception {
        var f = files(); var source = new String(f.get(B),StandardCharsets.UTF_8);
        int start = source.indexOf("\"dependencies\"");
        f.put(B,utf8(source.substring(0,start)+source.substring(start).replaceFirst("(?m)^      1,","      2,")));
        // The fixture uses eight spaces in this array, so perform a precise property mutation.
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var bp = mapper.readTree(f.get(B));
        ((com.fasterxml.jackson.databind.node.ArrayNode)bp.at("/dependencies/0/version")).set(1,
                mapper.getNodeFactory().numberNode(10));
        f.put(B,mapper.writeValueAsBytes(bp));
        assertEquals("PACK-001",assertThrows(InputProblem.class,()->SourceReader.read(f)).code());
    }

    @Test void validatesCanonicalScalarsStemsAndExactLengths() {
        assertTrue(ItemRules.display("🌻".repeat(80)));
        assertFalse(ItemRules.display("🌻".repeat(81)));
        assertFalse(ItemRules.display("a\u0001b"));
        assertTrue(ItemRules.id("a".repeat(48)+":"+"z".repeat(48)));
        assertFalse(ItemRules.id("a".repeat(49)+":z"));
        for (String namespace : new String[]{"java","fabric","minecraft"}) assertFalse(ItemRules.id(namespace+":thing"));
    }
}
