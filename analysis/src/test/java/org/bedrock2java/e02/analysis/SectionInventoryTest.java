package org.bedrock2java.e02.analysis;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests the installed service using fresh observations, never expected-inventory objects in production. */
final class SectionInventoryTest {
    private static final String BP = "11111111-aaaa-4111-8111-111111111111";
    private static final String RP = "22222222-bbbb-4222-8222-222222222222";
    private static final String DATA = "33333333-cccc-4333-8333-333333333333";
    private static final String RES = "44444444-dddd-4444-8444-444444444444";
    private static final Version ONE = new Version(1,0,0);
    private static Payload text(String value) { return new Payload(value.getBytes(UTF_8)); }
    private static String manifest(boolean bp, int major) {
        String dependencies = bp
                ? "{\"module_name\":\"@example/weather\",\"version\":\"beta.11\"},"
                    + "{\"uuid\":\"" + RP + "\",\"version\":[1,0,0]}"
                : "{\"uuid\":\"" + BP + "\",\"version\":[1,0,0]}";
        return """
            {"format_version":2,"header":{"name":"%s","uuid":"%s","version":[%d,0,0]},
             "modules":[{"uuid":"%s","version":[1,0,0],"type":"%s"}],
             "dependencies":[%s],"unused":{"looks_like_a_ref":"%s"}}
            """.formatted(bp ? "literal.label.one" : "Violeta & Mar", bp ? BP : RP, major,
                    bp ? DATA : RES, bp ? "data" : "resources", dependencies, RES);
    }

    private static Reader service() {
        var providers = ServiceLoader.load(Reader.class).stream().toList();
        assertEquals(1, providers.size());
        return providers.getFirst().get();
    }
    private static Inventory read(Layout layout, Map<String,Payload> files) throws Exception {
        return service().read(new View(SCHEMA, layout, files));
    }
    private static void fault(String code, Map<String,Payload> files) {
        Fault result = assertThrows(Fault.class, () -> read(Layout.DIRECTORY, files));
        assertEquals(code, result.code());
        assertEquals(code, result.getMessage());
    }
    private static String sha(Payload value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.data()));
    }

    @ParameterizedTest @EnumSource(Layout.class)
    void preservesProvenanceByPresentation(Layout layout) throws Exception {
        String root = switch (layout) {
            case DIRECTORY -> "unrelated wrapper/prefix/";
            case ZIP -> "box/mix.MCPACK!/nested/";
            case MCADDON -> "bundles/tide.mcpack!/";
            case MCPACK -> "";
        };
        String man = root + "manifest.json", geo = root + "models/new/layout.json";
        var geometry = text("""
                {"minecraft:geometry":[{"description":{"identifier":"alpha:moon"}},
                  {"description":{"identifier":"alpha:moon"}}]}
                """);
        var mf = text(manifest(true,1));
        var inputs = Map.of(man,mf,geo,geometry);
        Inventory out = read(layout,inputs);
        assertEquals(SCHEMA,out.schema());
        assertEquals(layout,out.layout());
        assertEquals(List.of(new Pack(man,"literal.label.one",BP,ONE,List.of(new Component("data",DATA,ONE)),
                List.of(new Need("",null,"@example/weather","beta.11"), new Need(RP,ONE,"","")))),out.packs());
        assertEquals(List.of(new Entry(man,mf.size(),sha(mf),Family.MANIFEST,List.of()),
                new Entry(geo,geometry.size(),sha(geometry),Family.GEOMETRY,List.of(
                        new Definition("alpha:moon","/minecraft:geometry/0/description/identifier"),
                        new Definition("alpha:moon","/minecraft:geometry/1/description/identifier")))),out.files());
    }

    @Test void repeatsAndChangedVersionAreEvidenceNotResolution() throws Exception {
        var original = text(manifest(false,1)); var changed = text(manifest(false,2));
        var files = Map.of("new-B/manifest.json", text(manifest(true,1)),
                "new-R/manifest.json", changed, "rose/manifest.json", original);
        var out = read(Layout.DIRECTORY,files);
        assertEquals(List.of("new-B/manifest.json","new-R/manifest.json","rose/manifest.json"),
                out.packs().stream().map(Pack::manifest).toList());
        var target = out.packs().get(1); var repeated = out.packs().getLast();
        assertEquals(new Version(2,0,0), target.version());
        assertEquals(ONE, repeated.version());
        assertEquals(RP,target.uuid()); assertEquals(RP,repeated.uuid());
        assertEquals(target.modules(),repeated.modules());
        assertFalse(target.modules().stream().anyMatch(module -> module.uuid().equals(target.uuid())));
        assertEquals(List.of(new Need("",null,"@example/weather","beta.11"),new Need(RP,ONE,"","")),
                out.packs().getFirst().dependencies());
        assertEquals(3,out.files().size());
        assertNotEquals(out.files().get(1).sha256(),out.files().get(2).sha256());
        var keys = new ArrayList<>(files.keySet());
        Collections.reverse(keys);
        var reversed = new LinkedHashMap<String,Payload>();
        keys.forEach(k -> reversed.put(k,files.get(k)));
        assertEquals(out,read(Layout.DIRECTORY,reversed));
        fault("PACK-001", Map.of("manifest.json",text(manifest(false,2).replace(RES,RP))));
    }

    @Test void anyUnprojectedByteStillChangesEvidence() throws Exception {
        String first = manifest(true,1);
        var a = read(Layout.DIRECTORY, Map.of("manifest.json",text(first)));
        var b = read(Layout.DIRECTORY, Map.of("manifest.json",text(first.replace("looks_like_a_ref","uninterpreted"))));
        assertEquals(a.packs(), b.packs());
        assertNotEquals(a.files().getFirst().sha256(), b.files().getFirst().sha256());
        assertNotEquals(a.files().getFirst().bytes(), b.files().getFirst().bytes());
    }

    @Test void oversizedJsonInLastLeafIsRejectedBeforeFirstParse() {
        // A malformed first manifest would be JSON-001 if decoding started before all sizes were checked.
        fault("LIMIT-001", Map.of("a/manifest.json",text("{"),"z/manifest.json",text(manifest(false,1)),
                "z/particles/t.json",new Payload(new byte[MIB + 1])));
        // Opaque bytes of the same size are not subjected to a made-up JSON limit or parser.
        assertDoesNotThrow(() -> read(Layout.DIRECTORY,Map.of("manifest.json",text(manifest(true,1)),
                "functions/tick.json",new Payload(new byte[MIB + 1]))));
    }

    @Test void tokenLimitIsSharedByRecognizedLeavesIncludingIgnoredContent() throws Exception {
        var large = text("[" + "0,".repeat(223_000) + "0]");
        var files = new LinkedHashMap<String,Payload>();
        files.put("manifest.json",text(manifest(true,1)));
        for (int i=0;i<4;i++) files.put("items/f" + i + ".json",large);
        assertEquals(5,read(Layout.DIRECTORY,files).files().size());
        files.put("entities/overflow.json",large);
        fault("LIMIT-001",files);
    }

    @Test void definitionLimitSpansDifferentPacksAndPreservesDuplicates() throws Exception {
        String shape = "{\"description\":{\"identifier\":\"new:repeat\"}}";
        Payload half = text("{\"minecraft:geometry\":[" + (shape + ",").repeat(2047) + shape + "]}");
        var files = new LinkedHashMap<String,Payload>();
        files.put("first/manifest.json",text(manifest(true,1))); files.put("last/manifest.json",text(manifest(false,1)));
        files.put("first/models/g.json",half); files.put("last/models/g.json",half);
        assertEquals(4096,read(Layout.DIRECTORY,files).files().stream().mapToInt(e->e.definitions().size()).sum());
        files.put("last/items/one.json",text("{\"minecraft:item\":" + shape + "}"));
        fault("LIMIT-001",files);
    }

    @ParameterizedTest @ValueSource(strings={"../manifest.json","a/../manifest.json","AUX/file.json"})
    void invalidNamesAreRejectedByTheLiveService(String name) {
        fault("PATH-001",Map.of(name,text("{}")));
    }

    @Test void rejectionNeverMutatesInputAndInterruptionWins() throws Exception {
        var malformed = text("{\"x\":1,\"x\":2}");
        String before = sha(malformed);
        fault("JSON-001",Map.of("manifest.json",malformed));
        assertEquals(before,sha(malformed));
        fault("PACK-001",Map.of("a/manifest.json",text(manifest(true,1)),"outside.bin",text("ignored?")));
        fault("PACK-001",Map.of("manifest.json",text(manifest(true,1)),"inner/manifest.json",text(manifest(false,1))));
        Reader reader = service();
        Thread.currentThread().interrupt();
        try { assertThrows(InterruptedException.class,() -> reader.read(null)); }
        finally { assertTrue(Thread.interrupted()); }
    }
    @Test void syntheticNineteenLeafShapeThroughActualReader() throws Exception {
        var input = new LinkedHashMap<String,Payload>();
        String cleanBP = manifest(true,1).replace("{\"module_name\":\"@example/weather\",\"version\":\"beta.11\"},","");
        input.put("bp/manifest.json",text(cleanBP));
        input.put("rp/manifest.json",text(manifest(false,1)));
        String id = "{\"description\":{\"identifier\":\"example:paper\"}}";
        input.put("bp/entities/paper.json",text("{\"minecraft:entity\":" + id + "}"));
        input.put("rp/entity/paper.json",text("{\"minecraft:client_entity\":" + id + "}"));
        input.put("rp/particles/light.json",text("{\"particle_effect\":" + id + "}"));
        input.put("rp/models/paper.json",text("{\"minecraft:geometry\":[" + id + "]}"));
        for (int i=0; i<3; i++) input.put("bp/functions/sample"+i+".mcfunction",text("opaque-"+i));
        input.put("bp/functions/tick.json",text("not JSON; not a definition"));
        for (int i=0; i<8; i++) input.put("rp/texts/example"+i+".lang",text("label="+i));
        input.put("rp/textures/example.png",new Payload(new byte[]{5,0,-1}));
        var plain = read(Layout.DIRECTORY,input);
        assertEquals(2,plain.packs().size());
        assertEquals(19,plain.files().size());
        assertEquals(6,plain.files().stream().filter(f -> f.path().startsWith("bp/")).count());
        assertEquals(13,plain.files().stream().filter(f -> f.path().startsWith("rp/")).count());
        assertEquals(4,plain.files().stream().mapToInt(f -> f.definitions().size()).sum());
        assertEquals(List.of(new Need(RP,ONE,"","")),plain.packs().getFirst().dependencies());
        assertEquals(List.of(new Need(BP,ONE,"","")),plain.packs().getLast().dependencies());
        var wrapped = new LinkedHashMap<String,Payload>();
        input.forEach((key,value) -> wrapped.put(key.replaceFirst("/",".mcpack!/"),value));
        for (var layout : List.of(Layout.ZIP,Layout.MCADDON)) {
            var output = read(layout,wrapped);
            assertEquals(19,output.files().size());
            for (int i=0;i<19;i++) {
                var file = plain.files().get(i);
                assertEquals(new Entry(file.path().replaceFirst("/",".mcpack!/"),file.bytes(),file.sha256(),
                        file.family(),file.definitions()),output.files().get(i));
            }
        }
        for (int p=0; p<2; p++) {
            String pack = p==0 ? "bp/" : "rp/";
            var single = new LinkedHashMap<String,Payload>();
            input.forEach((key,value) -> { if (key.startsWith(pack)) single.put(key.substring(3),value); });
            var loose = read(Layout.MCPACK,single);
            assertEquals(p==0 ? 6 : 13,loose.files().size());
            assertEquals(plain.packs().get(p).dependencies(),loose.packs().getFirst().dependencies());
        }
    }
}
