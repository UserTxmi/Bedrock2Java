package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class InventoryGraphTest {
    static final Version V=new Version(1,0,0);
    static final String H="00000000-0000-4000-8000-000000000001", M="00000000-0000-4000-8000-000000000002";
    static final String HASH="a".repeat(64);
    static final Component DATA=new Component("data",M,V);
    static final Pack ROOT=pack("manifest.json", List.of());
    static Pack pack(String path,List<Need> needs) { return new Pack(path,"Nombre",H,V,List.of(DATA),needs); }
    static Entry entry(String path,Family family) { return new Entry(path,10,HASH,family,List.of()); }
    static Inventory directory(List<Pack> packs,List<Entry> files) { return new Inventory(SCHEMA,Layout.DIRECTORY,packs,files); }
    static Inventory sample(Pack pack, Entry... others) {
        var fs=new ArrayList<>(List.of(others)); fs.add(entry(pack.manifest(),Family.MANIFEST));
        fs.sort(Comparator.comparing(Entry::path)); return directory(List.of(pack),fs);
    }
    static void rejects(String code,Inventory inventory) {
        assertEquals(code,assertThrows(Fault.class,()->InventoryGraph.resolve(inventory,new Budget())).code());
    }
    @Test void semanticHeaderNotModuleAndOrderedNeeds() throws Exception {
        var p=pack("manifest.json",List.of(new Need(M,V,"",""),new Need("",null,"@minecraft/server","beta"),
            new Need(H,new Version(1,2,3),"",""),new Need(H,V,"","")));
        var got=InventoryGraph.resolve(sample(p),new Budget());
        assertEquals(List.of(Resolution.MISSING,Resolution.EXTERNAL,Resolution.VERSION,Resolution.MATCH),
                got.stream().map(Edge::resolution).toList());
        assertEquals(List.of(0,1,2,3),got.stream().map(Edge::index).toList());
        assertEquals(List.of("manifest.json"),got.get(2).candidates());
    }
    @Test void rejectInvalidTransportAndMalformedPackProjections() {
        var base=sample(ROOT);
        rejects("CONTRACT-001",null);
        rejects("CONTRACT-001",new Inventory("inspect/wrong",Layout.MCPACK,base.packs(),base.files()));
        rejects("CONTRACT-001",new Inventory(SCHEMA,null,base.packs(),base.files()));
        rejects("CONTRACT-001",directory(List.of(),base.files()));
        for (Pack p:List.of(
            new Pack("manifest.json"," ",H,V,List.of(DATA),List.of()),
            new Pack("manifest.json","A\u202EB",H,V,List.of(DATA),List.of()),
            new Pack("manifest.json","A\ud800",H,V,List.of(DATA),List.of()),
            new Pack("manifest.json","A✓","00000000-0000-0000-0000-000000000000",V,List.of(DATA),List.of()),
            new Pack("manifest.json","A✓",M,V,List.of(DATA),List.of()),
            new Pack("manifest.json","A✓",H,new Version(-1,0,0),List.of(DATA),List.of()),
            new Pack("manifest.json","A✓",H,V,List.of(),List.of()),
            new Pack("manifest.json","A✓",H,V,List.of(DATA,DATA),List.of()),
            new Pack("manifest.json","A✓",H,V,List.of(DATA,new Component("resources",H,V)),List.of()),
            new Pack("manifest.json","A✓",H,V,List.of(new Component("DATA",M,V)),List.of()),
            pack("manifest.json",List.of(new Need(M,V,"mod","x"))),
            pack("manifest.json",List.of(new Need("",null,"mod"," "))))) rejects("CONTRACT-001",sample(p));
        rejects("LIMIT-001",sample(new Pack("manifest.json","🍋".repeat(161),H,V,List.of(DATA),List.of())));
        rejects("LIMIT-001",sample(pack("manifest.json",Collections.nCopies(65,new Need(M,V,"","")))));
    }
    @Test void rejectPathIdentityAncestryAndNonportableForms() {
        for(String p:List.of("x/../a","a/","a//c","foo!","folder/cOn .txt","..","x\\z","a/b.","Z:zz","a/ b",
                "a/b.mcpack","A.ZiP","Y.mcADDON","x!/y","z!/foo","x.mcpack!/a.mcpack!/b")) {
            rejects("CONTRACT-001",sample(ROOT,entry(p,Family.OTHER)));
        }
        rejects("CONTRACT-001",sample(ROOT,entry("A/x",Family.OTHER),entry("a/y",Family.OTHER)));
        rejects("CONTRACT-001",sample(ROOT,entry("a",Family.OTHER),entry("a/y",Family.OTHER)));
        rejects("CONTRACT-001",sample(ROOT,entry("a.json",Family.OTHER),entry("a.json",Family.OTHER)));
        var a=pack("a/manifest.json",List.of());
        rejects("CONTRACT-001",directory(List.of(ROOT,a),List.of(entry(a.manifest(),Family.MANIFEST),entry(ROOT.manifest(),Family.MANIFEST))));
        rejects("CONTRACT-001",sample(a,entry("ab/x",Family.OTHER)));
        rejects("CONTRACT-001",directory(List.of(a),List.of(entry("a/file",Family.OTHER))));
        rejects("CONTRACT-001",sample(ROOT,entry("folder/manifest.json",Family.OTHER)));
        rejects("CONTRACT-001",directory(List.of(ROOT),List.of(entry("z",Family.OTHER),entry(ROOT.manifest(),Family.MANIFEST))));
        rejects("LIMIT-001",sample(ROOT,entry("a".repeat(65),Family.OTHER)));
        rejects("LIMIT-001",sample(ROOT,entry("x/".repeat(MAX_DEPTH)+"z",Family.OTHER)));
    }
    @Test void nestedAndLooseWrappersAreProvenanceNotPackIdentities() throws Exception {
        String root="archive/p.McPaCk!/wrapper/manifest.json";
        var p=pack(root,List.of(new Need(H,V,"","")));
        var in=sample(p);
        assertEquals(List.of(root),InventoryGraph.resolve(in,new Budget()).getFirst().candidates());
        rejects("CONTRACT-001",new Inventory(SCHEMA,Layout.MCPACK,in.packs(),in.files()));
        var q=pack("archive/p.McPaCk!/wrapper2/manifest.json",List.of());
        rejects("CONTRACT-001",directory(List.of(p,q),List.of(entry(root,Family.MANIFEST),entry(q.manifest(),Family.MANIFEST))));
        var loose=pack("loose/manifest.json",List.of());
        rejects("CONTRACT-001",directory(List.of(p,loose),List.of(entry(root,Family.MANIFEST),entry(loose.manifest(),Family.MANIFEST))));
        assertEquals(List.of(),InventoryGraph.resolve(sample(pack("folder.mcpack/manifest.json",List.of())),new Budget()));
    }
    @Test void familiesOnlyAttestObservableLocationsAndPointers() throws Exception {
        var valid=List.of(
            entry("functions/a.mcfunction",Family.FUNCTION),entry("functions/tick.json",Family.OTHER),
            entry("scripts/nest/z.js",Family.SCRIPT),entry("textures/i.png",Family.TEXTURE),entry("texts/a.lang",Family.LANGUAGE),
            entry("items/not-shaped.json",Family.OTHER),
            new Entry("entity/shape.json",16,HASH,Family.CLIENT_ENTITY,List.of(new Definition("nombre:entidad","/minecraft:client_entity/description/identifier"))),
            new Entry("models/shape.json",16,HASH,Family.GEOMETRY,List.of(new Definition("uno","/minecraft:geometry/0/description/identifier"),
                new Definition("uno","/minecraft:geometry/1/description/identifier"))));
        assertTrue(InventoryGraph.resolve(sample(ROOT,valid.toArray(Entry[]::new)),new Budget()).isEmpty());
        for (Entry e:List.of(entry("item.json",Family.MANIFEST),entry("items/foo.json",Family.ITEM),
                entry("scripts/a.js",Family.OTHER),entry("nested/texts/a.lang",Family.LANGUAGE),
                new Entry("f",1,"Z".repeat(64),Family.OTHER,List.of()),
                new Entry("f",-1,HASH,Family.OTHER,List.of()),
                new Entry("f",1,HASH,Family.OTHER,List.of(new Definition("foo","/x"))),
                new Entry("models/s.json",12,HASH,Family.GEOMETRY,List.of(new Definition("foo","/minecraft:geometry/1/description/identifier"))),
                new Entry("entity/s.json",12,HASH,Family.ENTITY,List.of(new Definition("x","/minecraft:entity/description/identifier")))))
            rejects("CONTRACT-001",sample(ROOT,e));
        rejects("LIMIT-001",sample(ROOT,new Entry("items/b.json",MIB+1,HASH,Family.OTHER,List.of())));
        rejects("LIMIT-001",sample(ROOT,new Entry("opaque",MAX_FILE+1,HASH,Family.OTHER,List.of())));
        rejects("LIMIT-001",directory(List.of(ROOT),Collections.nCopies(MAX_FILES+1,entry("f",Family.OTHER))));
    }
    @Test void interruptWinsOverExpiredClockAndInvalidInventory() {
        long[] t={11}; var b=new Budget(()->t[0]); t[0]+=30_000_000_000L;
        Thread.currentThread().interrupt();
        try { assertThrows(InterruptedException.class,()->InventoryGraph.resolve(null,b)); }
        finally { Thread.interrupted(); }
        assertEquals("LIMIT-001",assertThrows(Fault.class,()->InventoryGraph.resolve(null,b)).code());
    }
}
