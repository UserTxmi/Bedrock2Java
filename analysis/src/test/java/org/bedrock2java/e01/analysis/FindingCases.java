package org.bedrock2java.e01.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.analysis.planner.Planner;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.SourceItem;
import org.bedrock2java.e01.bedrock.SourceReader;
import org.bedrock2java.e01.bedrock.assets.Assets;

/** Synthetic single-fault inputs. All fixture access is outside the real provider. */
final class FindingCases {
    static final ObjectMapper JSON = new ObjectMapper();
    private static final Analyzer PROVIDER = ServiceLoader.load(Analyzer.class).findFirst().orElseThrow();
    private static final String BP = "BP/manifest.json", RP = "RP/manifest.json", ITEM = "BP/items/lima.json";
    private static final String ATLAS = "RP/textures/item_texture.json", PNG = "RP/textures/items/lima.png";
    private static final String C = "/minecraft:item/components", NAME = C + "/minecraft:display_name/value";
    private final Map<String, Analysis> cases = new LinkedHashMap<>();
    private final Snapshot lima = Vectors.input("lima");

    private FindingCases() throws Exception {}
    static Map<String, Analysis> all() throws Exception {
        var s = new FindingCases();
        s.items(); s.manifests(); s.atlas(); s.png(); s.snapshot(); s.typed();
        return s.cases;
    }

    private interface Edit { void apply(Map<String, Bytes> files) throws Exception; }
    private void run(String label, Edit edit) throws Exception {
        var files = new HashMap<>(lima.files()); edit.apply(files);
        add(label, PROVIDER.analyze(new Snapshot(files), Mode.STRICT));
    }
    private void add(String label, Analysis outcome) {
        if (cases.putIfAbsent(label, outcome) != null) throw new AssertionError("Duplicate case " + label);
    }
    private static Bytes bytes(String text) { return new Bytes(text.getBytes(StandardCharsets.UTF_8)); }
    private static Map<String,Bytes> edited(Snapshot snapshot,String file,String pointer,String json) throws Exception {
        var files = new HashMap<>(snapshot.files()); edit(files,file,pointer,json); return files;
    }
    private static void edit(Map<String,Bytes> files,String file,String pointer,String json) throws Exception {
        JsonNode root = JSON.readTree(files.get(file).data());
        int slash = pointer.lastIndexOf('/'); var parent=(ObjectNode)root.at(pointer.substring(0,slash));
        String key=pointer.substring(slash+1);
        if(json==null) parent.remove(key); else parent.set(key,JSON.readTree(json));
        files.put(file,new Bytes(JSON.writeValueAsBytes(root)));
    }
    private void field(String label,String file,String pointer,String json) throws Exception {
        run(label,f -> edit(f,file,pointer,json));
    }
    private void items() throws Exception {
        for (Mode mode:Mode.values()) {
            add("lima-"+mode, PROVIDER.analyze(lima,mode));
            add("missing-"+mode, PROVIDER.analyze(Vectors.input("missing"),mode));
            add("glint-"+mode, PROVIDER.analyze(new Snapshot(edited(lima,ITEM,C+"/minecraft:glint","true")),mode));
            add("literal-"+mode, PROVIDER.analyze(new Snapshot(edited(lima,ITEM,NAME,"\"Limón 🍋\"")),mode));
            add("format-"+mode, PROVIDER.analyze(new Snapshot(edited(lima,ITEM,NAME,"\"§CLima\"")),mode));
        }
        run("item-count",f->f.remove(ITEM));
        run("json-bom",f->f.put(ITEM,bytes("\uFEFF{}")));
        run("json-empty",f->f.put(ITEM,bytes("")));
        run("json-utf8",f->f.put(ITEM,new Bytes(new byte[]{(byte)0xc1})));
        run("json-syntax",f->f.put(ITEM,bytes("{\"private-input-marker\":")));
        run("json-duplicate",f->f.put(ITEM,bytes("{\"a\":1,\"a\":1}")));
        run("json-trailing",f->f.put(ITEM,bytes("{} true")));
        field("item-version",ITEM,"/format_version","\"0\"");
        field("item-object",ITEM,"/minecraft:item","[]");
        field("item-unknown",ITEM,C+"/unknown","true");
        field("item-required",ITEM,C+"/minecraft:display_name",null);
        field("item-blank",ITEM,NAME,"\" \"");
        field("item-id",ITEM,"/minecraft:item/description/identifier","\"minecraft:x\"");
        field("item-stack",ITEM,C+"/minecraft:max_stack_size","65");
        field("item-stack-zero",ITEM,C+"/minecraft:max_stack_size","0");
        field("item-icon",ITEM,C+"/minecraft:icon/textures/default","\"UPPER\"");
        field("item-glint-type",ITEM,C+"/minecraft:glint","44");
    }
    private void manifests() throws Exception {
        run("pack-absent",f->f.remove(RP));
        field("pack-header-repeat",RP,"/header/uuid","\"01eea15b-7e62-55b0-b0ba-3c867aaf677a\"");
        field("pack-module-repeat",RP,"/modules/0/uuid","\"1c581662-2dc9-5d4a-90e8-c0033602153a\"");
        field("pack-dependency",BP,"/dependencies/0/version","[3,0,0]");
        field("pack-kind",BP,"/modules/0/type","\"other\"");
        field("pack-engine",BP,"/header/min_engine_version","[1,22,0]");
        field("pack-count",BP,"/modules","[]");
        field("pack-uuid",BP,"/header/uuid","\"private-input-marker\"");
        field("pack-triple",RP,"/header/version","[1,0]");
        field("pack-integer",RP,"/header/version","[1,-1,0]");
    }
    private void atlas() throws Exception {
        run("atlas-absent",f->f.remove(ATLAS));
        run("asset-extra",f->f.put("RP/textures/items/other.png",f.get(PNG)));
        field("atlas-pack-name",ATLAS,"/resource_pack_name","\" \"");
        field("atlas-name-type",ATLAS,"/texture_name","0");
        field("atlas-kind",ATLAS,"/texture_name","\"terrain\"");
        field("atlas-map",ATLAS,"/texture_data","[]");
        field("atlas-key",ATLAS,"/texture_data","{}");
        field("atlas-count",ATLAS,"/texture_data/other","{}");
        field("atlas-path",ATLAS,"/texture_data/icon_lima/textures","\"invalid\"");
        field("atlas-reserved",ATLAS,"/texture_data/icon_lima/textures","\"textures/items/aux\"");
        field("atlas-object",ATLAS,"/texture_data/icon_lima","[]");
        field("atlas-unknown",ATLAS,"/extra","false");
        field("atlas-required",ATLAS,"/texture_data/icon_lima/textures",null);
    }
    private void png() throws Exception {
        for (var e:FindingPngCases.samples(lima.files().get(PNG).data()).entrySet())
            run("png-"+e.getKey(),f->f.put(PNG,new Bytes(e.getValue())));
    }
    private void snapshot() throws Exception {
        add("snapshot-absent",PROVIDER.analyze(null,Mode.STRICT));
        add("snapshot-mode",PROVIDER.analyze(lima,null));
        var ticks=new AtomicLong();
        add("deadline",new SectionAnalyzer(()->ticks.getAndAdd(30_000_000_000L)).analyze(lima,Mode.STRICT));
        run("count",f->{f.clear(); for(int i=0;i<33;i++)f.put("BP/items/f"+i+".json",bytes(""));});
        run("length",f->f.put("x".repeat(395),bytes("")));
        run("depth",f->f.put("a/b/c/d/e/f/t.json",bytes("")));
        run("ambiguous",f->f.put("bp/items/lima.json",bytes("")));
        run("directories",f->{f.clear();for(int i=0;i<22;i++)f.put("x"+i+"/y/z/n.json",bytes(""));});
        run("component",f->f.put("bad name.json",bytes("")));
        run("extension",f->f.put("doc.a b",bytes("")));
        run("repeated-extension",f->f.put("doc.a.json",bytes("")));
        run("file-type",f->f.put("notes.txt",bytes("")));
        run("extra-file",f->f.put("other.json",bytes("")));
        run("file-size",f->f.put(ITEM,new Bytes(new byte[65_537])));
        run("total",f->{f.clear(); var b=new Bytes(new byte[65_536]);
            for(int i=0;i<17;i++)f.put("BP/items/f"+i+".json",b);});
    }
    private static SourceItem change(SourceItem s, String field, Object v) {
        return new SourceItem(field.equals("pack")?(UUID)v:s.pack(),field.equals("path")?(String)v:s.itemPath(),
                field.equals("id")?(String)v:s.id(),field.equals("name")?(String)v:s.name(),
                field.equals("stack")?(int)v:s.stack(),field.equals("key")?(String)v:s.iconKey(),
                field.equals("glint")?(Boolean)v:s.glint());
    }
    private void typed() throws Exception {
        var files=new HashMap<String,byte[]>();
        lima.files().forEach((path,value)->files.put(path,value.data()));
        var original=SourceReader.read(files); var a=Assets.resolve(files,original);
        var s=change(original,"name","Limón 🍋");
        for(var m:Mode.values()){
            add("typed-valid-"+m,Planner.plan(s,a,m));
            add("typed-glint-"+m,Planner.plan(change(s,"glint",true),a,m));
            add("typed-format-"+m,Planner.plan(change(s,"name","§CLima"),a,m));
        }
        add("typed-mode",Planner.plan(s,a,null));
        add("typed-missing",Planner.plan(null,a,Mode.STRICT));
        add("typed-path",Planner.plan(change(s,"path","private-input-marker"),a,Mode.STRICT));
        add("typed-uuid",Planner.plan(change(s,"pack",new UUID(0,0)),a,Mode.STRICT));
        add("typed-id",Planner.plan(change(s,"id","BAD:private-input-marker"),a,Mode.STRICT));
        add("typed-stack",Planner.plan(change(s,"stack",65),a,Mode.STRICT));
        add("typed-key",Planner.plan(change(s,"key","UPPER"),a,Mode.STRICT));
        add("typed-asset",Planner.plan(s,null,Mode.STRICT));
        add("typed-no-bytes",Planner.plan(s,new Asset(PNG,null,a.sha256()),Mode.STRICT));
        add("typed-oversize",Planner.plan(s,new Asset(PNG,new Bytes(new byte[65_537]),a.sha256()),Mode.STRICT));
        add("typed-digest",Planner.plan(s,new Asset(PNG,a.png(),"0".repeat(64)),Mode.STRICT));
        add("typed-multiple",Planner.plan(change(change(s,"name","§CLima"),"stack",65),null,null));
    }
}
