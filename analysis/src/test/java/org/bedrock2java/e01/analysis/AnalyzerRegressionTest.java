package org.bedrock2java.e01.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class AnalyzerRegressionTest {
    private static final Analyzer SERVICE = ServiceLoader.load(Analyzer.class).findFirst().orElseThrow();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String RUBY_FILE="BP/items/probe.json", ATLAS="RP/textures/item_texture.json";
    private static final String COMPONENTS="/minecraft:item/components";

    private static Map<String,Bytes> ruby() throws Exception { return new HashMap<>(Vectors.input("ruby").files()); }
    private static ObjectNode tree(Map<String,Bytes> files,String key) throws Exception {
        return (ObjectNode)JSON.readTree(files.get(key).data());
    }
    private static void put(Map<String,Bytes> f,String k,ObjectNode n) throws Exception {
        f.put(k,new Bytes(JSON.writeValueAsBytes(n)));
    }
    private static Ready ready(Map<String,Bytes> f,Mode mode) {
        var r=assertInstanceOf(Ready.class,SERVICE.analyze(new Snapshot(f),mode));
        assertTrue(r.findings().stream().noneMatch(x->x.severity()==Severity.ERROR || x.severity()==Severity.FATAL));
        return r;
    }
    private static Finding failure(Map<String,Bytes> f,Mode mode,String code) {
        var r=assertInstanceOf(Rejected.class,SERVICE.analyze(new Snapshot(f),mode));
        return r.findings().stream().filter(x->x.code().equals(code) && x.severity()==Severity.ERROR)
                .findFirst().orElseThrow(()->new AssertionError("Expected "+code+"; got "+r.findings()));
    }

    @ParameterizedTest @ValueSource(strings={"ruby","azure","lima"})
    void actualPlanBothModesAndEveryProperty(String key) throws Exception {
        var input=Vectors.input(key); var expected=Vectors.plan(key);
        for (Mode mode:Mode.values()) {
            var r=ready(input.files(),mode);
            assertEquals(expected,r.plan());
            assertEquals(4,r.findings().size());
            for (String ptr:List.of("/minecraft:item/description/identifier",COMPONENTS+"/minecraft:display_name/value",
                    COMPONENTS+"/minecraft:max_stack_size",COMPONENTS+"/minecraft:icon/textures/default")) {
                var found=r.findings().stream().filter(x->ptr.equals(x.property())).findFirst().orElseThrow();
                assertEquals(expected.origin().itemSource(),found.source()); assertEquals(expected.item().id(),found.item());
                assertEquals(Fidelity.EXACT,found.fidelity());
                assertFalse(found.cause().isBlank() || found.impact().isBlank() || found.action().isBlank() || found.remedy().isBlank());
            }
        }
    }
    @Test void missingModesNeverYieldAPlan() throws Exception {
        for(Mode mode:Mode.values()) {
            var fail=failure(Vectors.input("missing").files(),mode,"TEXTURE-001");
            assertEquals("b2j_test:missing",fail.item());assertEquals("RP/textures/items/missing.png",fail.source());
        }
    }
    @Test void glintPolicyNoSuppression() throws Exception {
        var f=new HashMap<>(Vectors.input("lima").files());
        String path="BP/items/lima.json";var item=tree(f,path);
        var c=(ObjectNode)item.at(COMPONENTS);c.put("minecraft:glint",true);put(f,path,item);
        var loss=failure(f,Mode.STRICT,"LOSS-001");assertEquals(Fidelity.UNSUPPORTED,loss.fidelity());
        assertEquals(COMPONENTS+"/minecraft:glint",loss.property());
        var converted=ready(f,Mode.PERMISSIVE);
        assertEquals(Vectors.plan("lima"),converted.plan());
        var warn=converted.findings().stream().filter(x->"LOSS-001".equals(x.code())).findFirst().orElseThrow();
        assertEquals(Severity.WARNING,warn.severity());assertEquals(Fidelity.PARTIAL,warn.fidelity());
        c.put("minecraft:glint",false);put(f,path,item);
        for(Mode mode:Mode.values())assertTrue(ready(f,mode).findings().stream().noneMatch(x->x.code().equals("LOSS-001")));
    }
    @ParameterizedTest @ValueSource(strings={"id","name","stack","itemPath","iconKey","texturePath","pngBytes","pack"})
    void independentValueAndReferenceMutations(String change) throws Exception {
        var f=ruby();var item=tree(f,RUBY_FILE);var c=(ObjectNode)item.at(COMPONENTS);var base=Vectors.plan("ruby");
        var expectedItem=base.item();var expectedOrigin=base.origin();var expectedPng=base.png();var pack=base.pack();
        String itemPath=RUBY_FILE, iconFile=expectedOrigin.iconSource(), key=expectedOrigin.textureKey();
        switch(change) {
            case "id" -> { ((ObjectNode)item.at("/minecraft:item/description")).put("identifier","orchard:plum");
                expectedItem=new Item("orchard:plum",expectedItem.name(),expectedItem.stack()); }
            case "name" -> { ((ObjectNode)c.get("minecraft:display_name")).put("value","Lima 🍋 / \"Luz\"");
                expectedItem=new Item(expectedItem.id(),"Lima 🍋 / \"Luz\"",expectedItem.stack()); }
            case "stack" -> { c.put("minecraft:max_stack_size",5);
                expectedItem=new Item(expectedItem.id(),expectedItem.name(),5); }
            case "itemPath" -> { f.remove(RUBY_FILE); itemPath="BP/items/independent_file.json"; }
            case "iconKey" -> { var atlas=tree(f,ATLAS);var entries=(ObjectNode)atlas.get("texture_data");
                var ref=entries.remove(key);key="independent_key";entries.set(key,ref);put(f,ATLAS,atlas);
                ((ObjectNode)c.at("/minecraft:icon/textures")).put("default",key); }
            case "texturePath" -> { var atlas=tree(f,ATLAS);String stem="other_image";
                ((ObjectNode)atlas.at("/texture_data/"+key)).put("textures","textures/items/"+stem);put(f,ATLAS,atlas);
                var bytes=f.remove(iconFile);iconFile="RP/textures/items/"+stem+".png";f.put(iconFile,bytes); }
            case "pngBytes" -> { expectedPng=Vectors.input("azure").files().get("RP/textures/items/azure.png");f.put(iconFile,expectedPng); }
            case "pack" -> { pack=UUID.fromString("fa57a4e1-38b7-47de-8ca1-cbe7a80ce8de");var bp=tree(f,"BP/manifest.json");
                ((ObjectNode)bp.get("header")).put("uuid",pack.toString());put(f,"BP/manifest.json",bp); }
            default -> fail("unexpected mutation");
        }
        put(f,itemPath,item);
        var actual=ready(f,Mode.STRICT).plan();
        assertEquals(new Origin(itemPath,iconFile,key),actual.origin());assertEquals(expectedItem,actual.item());
        assertEquals(expectedPng,actual.png());assertEquals(pack,actual.pack());
        assertEquals("b2j_"+pack.toString().replace("-",""),actual.modId());
        assertEquals(HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(expectedPng.data())),
                actual.pngSha256());
    }

    @Test void missingAfterRenamingBothReferencesUsesActualSourceAndIdentifier() throws Exception {
        var f=ruby();var i=tree(f,RUBY_FILE);((ObjectNode)i.at("/minecraft:item/description")).put("identifier","orchard:fruit");
        put(f,RUBY_FILE,i);var a=tree(f,ATLAS);((ObjectNode)a.at("/texture_data/icon_ruby")).put("textures","textures/items/unseen");
        put(f,ATLAS,a);f.remove("RP/textures/items/ruby.png");
        for(Mode m:Mode.values()){var e=failure(f,m,"TEXTURE-001");assertEquals("orchard:fruit",e.item());
            assertEquals("RP/textures/items/unseen.png",e.source());}
    }
    @ParameterizedTest @ValueSource(ints={1,64,0,65})
    void strictStackLimits(int value) throws Exception {
        var f=ruby();var i=tree(f,RUBY_FILE);((ObjectNode)i.at(COMPONENTS)).put("minecraft:max_stack_size",value);put(f,RUBY_FILE,i);
        for(Mode m:Mode.values()) {
            if(value==0||value==65)assertEquals(COMPONENTS+"/minecraft:max_stack_size",failure(f,m,"ITEM-001").property());
            else assertEquals(value,ready(f,m).plan().item().stack());
        }
    }
    @Test void malformedOrUnknownPropertiesCannotBeDowngradedInPermissiveMode() throws Exception {
        var f=ruby();var i=tree(f,RUBY_FILE);var c=(ObjectNode)i.at(COMPONENTS);
        c.put("minecraft:glint","true");put(f,RUBY_FILE,i);failure(f,Mode.PERMISSIVE,"ITEM-001");
        c.remove("minecraft:glint");c.put("custom:ignored",true);put(f,RUBY_FILE,i);
        assertEquals(COMPONENTS+"/custom:ignored",failure(f,Mode.PERMISSIVE,"UNSUPPORTED-001").property());
        var text=new String(f.get(RUBY_FILE).data(),StandardCharsets.UTF_8);
        f.put(RUBY_FILE,new Bytes(text.replace("\"format_version\":","\"format_version\":0,\"format_version\":")
                .getBytes(StandardCharsets.UTF_8)));failure(f,Mode.PERMISSIVE,"JSON-001");
    }
    @Test void countByteAndAggregateGuards() throws Exception {
        var f=ruby();f.put(RUBY_FILE,new Bytes(new byte[65_537]));failure(f,Mode.STRICT,"LIMIT-001");
        f.clear();var bytes=new Bytes(new byte[65_536]);
        for(int j=0;j<17;j++) f.put("BP/items/s"+j+".json",bytes);
        failure(f,Mode.STRICT,"LIMIT-001");
        f.clear(); for(int j=0;j<33;j++) f.put("BP/items/s"+j+".json",new Bytes(new byte[0]));
        failure(f,Mode.STRICT,"LIMIT-001");
    }
    @Test void unsafeOrUnexpectedNamesAndAmbiguityReject() throws Exception {
        for(String bad:List.of("RP/textures/items/CON.png","../item.json","/root.json","X/file..json","BP\\file.json","BP/items/foo..json")) {
            var f=ruby();f.put(bad,new Bytes(new byte[0]));failure(f,Mode.STRICT,"PATH-001");
        }
        var f=ruby();f.put("bp/items/test.json",new Bytes(new byte[0]));failure(f,Mode.STRICT,"PATH-001");
        f=ruby();f.put("scripts/test.js",new Bytes(new byte[0]));failure(f,Mode.PERMISSIVE,"UNSUPPORTED-001");
        f=ruby();f.put("BP/items/two.json",f.get(RUBY_FILE));failure(f,Mode.PERMISSIVE,"ITEM-001");
        f=ruby();f.put("a/b/c/d/e/f/g.json",new Bytes(new byte[0]));failure(f,Mode.STRICT,"LIMIT-001");
        f.clear();for(int i=0;i<22;i++) f.put("x"+i+"/y/z/w.json",new Bytes(new byte[0]));
        failure(f,Mode.STRICT,"LIMIT-001");
    }
    @Test void monotonicDeadlineRejectsLateResultsAndIsNotAHostWatchdog() throws Exception {
        var ticks=new AtomicLong();var delayed=new SectionAnalyzer(()->ticks.getAndAdd(30_000_000_000L));
        var rejected=assertInstanceOf(Rejected.class,delayed.analyze(Vectors.input("ruby"),Mode.STRICT));
        assertTrue(rejected.findings().stream().anyMatch(f->f.code().equals("LIMIT-001")));
    }
    @Test void exactlyOneRealAnalyzerInServiceRegistry() {
        assertEquals(1,ServiceLoader.load(Analyzer.class).stream().count());
        assertEquals(SectionAnalyzer.class,SERVICE.getClass());
    }
}
