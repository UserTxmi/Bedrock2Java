package org.bedrock2java.inspect;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;
import static org.bedrock2java.inspect.Samples.*;
import static org.junit.jupiter.api.Assertions.*;

import java.security.MessageDigest;
import java.util.*;
import org.junit.jupiter.api.Test;

/** The installed C port only. No reader, command, source bytes or filesystem are passed to the provider. */
class ProviderEvidenceTest {
    static Reporter provider() {
        var found=ServiceLoader.load(Reporter.class).stream().toList();
        assertEquals(1,found.size());
        return found.getFirst().get();
    }
    static String sha(String s) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(UTF_8))); }
    static void evidence(String name,Bundle b) throws Exception {
        StringBuilder sums=new StringBuilder("E02-C ").append(name);
        for (String s:List.of(b.json(),b.log(),b.html())) sums.append(" ").append(s.getBytes(UTF_8).length).append(":").append(sha(s));
        System.out.println(sums);
        assertEquals(JSON.valueToTree(b.report()),JSON.readTree(b.json()));
        assertEquals(OPEN+escape(b.log())+CLOSE,b.html());
        assertTrue(b.log().contains("no una conversión"));
    }
    @Test void fingerprintsForBothExitPathsAndVersionAndFamilyTraces() throws Exception {
        Reporter live=provider();
        var full=inventory(false);
        var solo=inventory(true);
        Bundle complete=live.render(full), issues=live.render(solo);
        evidence("FULL",complete); evidence("SOLO",issues);
        assertSame(full,complete.report().inventory());
        assertEquals(complete,live.render(full)); assertEquals(issues,live.render(solo));
        assertEquals(edges(false),complete.report().edges()); assertEquals(Status.ISSUES,issues.report().status());
        assertNotEquals(sha(complete.json()),sha(issues.json()));
        var versioned=new Pack(R,RED.name(),RP,new Version(2,0,0),RED.modules(),RED.dependencies());
        var version=live.render(new Inventory(SCHEMA,Layout.DIRECTORY,List.of(BLUE,versioned),full.files()));
        evidence("VERSION",version);
        assertTrue(version.log().contains(R+" · Rojo · versión 2.0.0"));
        assertEquals(List.of("DEP-VERSION"),version.report().issues().stream().map(Issue::code).toList());
        var e=full.files().getLast();
        var changed=new Entry(e.path(),e.bytes(),e.sha256(),e.family(),List.of(e.definitions().getFirst(),
            new Definition("geometry.changed",e.definitions().getLast().pointer())));
        var ids=live.render(new Inventory(SCHEMA,Layout.DIRECTORY,full.packs(),List.of(full.files().get(0),full.files().get(1),changed)));
        assertEquals(complete.report().edges(),ids.report().edges());
        assertEquals(e.sha256(),ids.report().inventory().files().getLast().sha256()); // C does not pretend to read the original bytes.
        for(String s:List.of(ids.json(),ids.log(),ids.html())) { assertTrue(s.contains("geometry.changed")); assertFalse(s.contains("geometry.two")); }
        evidence("ID-MUTATION",ids);
    }
    @Test void oneBadInputOrInterruptLeavesNoStateOnReusablePort() throws Exception {
        Reporter live=provider(); var original=inventory(false);
        var before=live.render(original);
        var forged=new Pack(R,RED.name(),RES,ONE,RED.modules(),RED.dependencies());
        assertEquals("CONTRACT-001",assertThrows(Fault.class,()->live.render(
                new Inventory(SCHEMA,Layout.DIRECTORY,List.of(BLUE,forged),original.files()))).code());
        Thread.currentThread().interrupt();
        try { assertThrows(InterruptedException.class,()->live.render(null)); }
        finally { Thread.interrupted(); }
        assertEquals(before,live.render(original));
    }
    @Test void virtualWrappersRemainVisibleInsteadOfLeakingHostOrNormalizingEvidence() throws Exception {
        var full=inventory(false);
        var packs=new ArrayList<Pack>(); var files=new ArrayList<Entry>();
        for (Pack p:full.packs()) {
            String path=p.manifest().replace("/manifest.json",".mcpack!/wrapped/manifest.json");
            packs.add(new Pack(path,p.name(),p.uuid(),p.version(),p.modules(),p.dependencies()));
        }
        for (Entry f:full.files()) files.add(new Entry(f.path().replaceFirst("/",".mcpack!/wrapped/"),f.bytes(),f.sha256(),f.family(),f.definitions()));
        var result=provider().render(new Inventory(SCHEMA,Layout.MCADDON,packs,files));
        assertEquals(List.of(Resolution.MATCH,Resolution.EXTERNAL,Resolution.MATCH),result.report().edges().stream().map(Edge::resolution).toList());
        assertEquals(Status.COMPLETE,result.report().status());
        for (Entry f:files) assertTrue(result.log().contains(f.path()));
        evidence("WRAPPED",result);
    }
    @Test void observableInputBudgetsAcceptExactLimitsRejectExcessWithoutPartialBundle() throws Exception {
        var reporter=provider();
        var root=new Pack("manifest.json",BLUE.name(),BLUE.uuid(),ONE,BLUE.modules(),List.of());
        var files=new ArrayList<Entry>();
        int mfBytes=128, consumed=mfBytes;
        for (int n=0;n<MAX_FILES-1;n++) {
            int bytes=Math.min(MAX_TOTAL-consumed,MAX_FILE);
            files.add(new Entry(String.format(Locale.ROOT,"f%04d",n),bytes,"0".repeat(64),Family.OTHER,List.of()));
            consumed+=bytes;
        }
        files.add(new Entry(root.manifest(),mfBytes,"1".repeat(64),Family.MANIFEST,List.of()));
        assertEquals(MAX_TOTAL,consumed); assertEquals(MAX_FILES,files.size());
        var atLimit=new Inventory(SCHEMA,Layout.MCPACK,List.of(root),files);
        var good=reporter.render(atLimit);
        assertEquals(Status.COMPLETE,good.report().status()); assertSame(atLimit,good.report().inventory());
        for(String s:List.of(good.json(),good.log(),good.html())) assertTrue(s.getBytes(UTF_8).length<=MAX_REPORT);
        Entry one=files.get(9);
        files.set(9,new Entry(one.path(),one.bytes()+1,one.sha256(),one.family(),List.of()));
        assertEquals("LIMIT-001",assertThrows(Fault.class,()->reporter.render(new Inventory(SCHEMA,Layout.MCPACK,List.of(root),files))).code());
        var defs=new ArrayList<Definition>();
        for(int i=0;i<4096;i++) defs.add(new Definition("geo.item","/minecraft:geometry/"+i+"/description/identifier"));
        var model=new Entry("models/g.json",MIB,"2".repeat(64),Family.GEOMETRY,defs);
        var manifest=files.getLast();
        var many=reporter.render(new Inventory(SCHEMA,Layout.DIRECTORY,List.of(root),List.of(manifest,model)));
        assertTrue(many.log().contains("4096 definiciones"));
        defs.add(new Definition("extra","/minecraft:geometry/4096/description/identifier"));
        assertEquals("LIMIT-001",assertThrows(Fault.class,()->reporter.render(new Inventory(SCHEMA,Layout.DIRECTORY,List.of(root),
                List.of(manifest,new Entry(model.path(),model.bytes(),model.sha256(),model.family(),defs))))).code());
    }
}
