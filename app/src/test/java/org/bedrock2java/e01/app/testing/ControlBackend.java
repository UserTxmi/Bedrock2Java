package org.bedrock2java.e01.app.testing;

import static org.bedrock2java.e01.Ports.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Produces fresh, non-playable synthetic files under the test workspace. Not production or packaged by installPrivate. */
public final class ControlBackend implements Backend {
    private static final String BASE="org/bedrock2java/e01/app/testing/FixtureMod";
    private static byte[] utf(String text) { return text.getBytes(StandardCharsets.UTF_8); }
    private static byte[] controlResource(String name) throws IOException {
        try(var in=ControlBackend.class.getResourceAsStream("/e01-control/"+name)) {
            if(in!=null) return in.readAllBytes();
        }
        // Used only by in-process JUnit. Installed controls use their bundled resource instead.
        String testRoot=System.getProperty("e01.root");
        if(testRoot==null) throw new IOException("control data unavailable");
        return Files.readAllBytes(Path.of(testRoot).resolve(name));
    }
    @Override public Result build(Plan p, Workspace w) throws IOException,InterruptedException {
        String key=Objects.toString(System.getenv("E01_CONTROL_CASE"),"");
        String marker=System.getenv("E01_CONTROL_MARKER");
        if(marker!=null) Files.writeString(Path.of(marker),"backend\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        if(key.equals("cache-failure"))
            return new Failed("CACHE-001","Falta la caché verificada o no es válida.",
                    "Comprobá la integridad de la caché privada y las versiones fijadas.",true);
        if(key.equals("cache-opaque"))
            return new Failed("CACHE-001","Synthetic cache detail.","Verify the local fixture.",true);
        if(key.equals("late")) {
            Files.writeString(w.root().resolve("partial"),"not publishable");
            return new Failed("BUILD-001","Fallo sintético tardío.","Reintentar.",true);
        }
        if(key.equals("build-limit") || key.equals("build-limit-early"))
            return new Failed("LIMIT-001","Presupuesto sintético agotado.","Revisar límites.",!key.endsWith("-early"));
        if(key.equals("cancel")) throw new InterruptedException();
        if(key.equals("wait")) {Thread.sleep(60000);throw new AssertionError("test timeout");}
        var out=new TreeMap<String,byte[]>();
        for (String n:List.of("gradlew","gradlew.bat","gradle/wrapper/gradle-wrapper.jar","gradle/wrapper/gradle-wrapper.properties"))
            out.put("project/"+n,controlResource(n));
        out.put("project/README.md",utf("Test fixture; not a playable mod. Rebuild with the pinned JDK and wrapper."));
        out.put("project/build.gradle",utf("// synthetic"));
        out.put("project/settings.gradle",utf("rootProject.name='control'"));
        out.put("project/src/main/java/"+BASE+".java",utf("package org.bedrock2java.e01.app.testing; public final class FixtureMod {}"));
        var members=new TreeMap<String,byte[]>();
        String[] item=p.item().id().split(":"); String ns=item[0], model=item[1], root="assets/"+ns+"/";
        members.put("fabric.mod.json",utf("{\"schemaVersion\":1,\"id\":\""+p.modId()+
            "\",\"version\":\"0.1.0\",\"entrypoints\":{\"main\":[\""+BASE.replace('/','.')+"\"]}}"));
        members.put(root+"items/"+model+".json",utf("{\"model\":{\"type\":\"minecraft:model\",\"model\":\""+ns+":item/"+model+"\"}}"));
        members.put(root+"models/item/"+model+".json",utf("{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\""+ns+":item/"+model+"\"}}"));
        members.put(root+"textures/item/"+model+".png",p.png().data());
        members.put(root+"lang/en_us.json",utf("{\"item."+ns+"."+model+"\":\"Test Lima\"}"));
        if(key.equals("invalid-model")) members.put(root+"models/item/"+model+".json",utf("{}"));
        members.forEach((n,b)->out.put("project/src/main/resources/"+n,b));
        try(var in=ControlBackend.class.getResourceAsStream("/"+BASE+".class")) {
            if(in==null) throw new IOException("control class absent"); members.put(BASE+".class",in.readAllBytes());
        }
        if(key.equals("no-class")) members.remove(BASE+".class");
        if(key.equals("jar-icon")) members.put(root+"textures/item/"+model+".png",new byte[]{1,2,3});
        var bytes=new ByteArrayOutputStream();
        try(var zip=new ZipOutputStream(bytes)) {
            if(key.equals("archive-count-limit")) for(int i=0;i<257;i++) {
                var extra=new ZipEntry("fixtures/resource"+i+".txt"); extra.setTime(315532800000L);
                zip.putNextEntry(extra); zip.write(i); zip.closeEntry();
            }
            if(key.equals("empty-jar-dir")) { var extra=new ZipEntry("other/");extra.setTime(315532800000L);zip.putNextEntry(extra);zip.closeEntry(); }
            for(var e:members.entrySet()) {var z=new ZipEntry(e.getKey());z.setTime(315532800000L);
                zip.putNextEntry(z);zip.write(e.getValue());zip.closeEntry();}
        }
        String jar="mod/"+p.modId()+"-0.1.0.jar";
        byte[] contents=bytes.toByteArray();
        if(key.equals("truncated-jar")) contents=Arrays.copyOf(contents,contents.length-32);
        out.put(jar,contents);
        if(key.equals("unexpected")) out.put("project/unexpected.txt",utf("control"));
        if(key.equals("wrapper")) out.put("project/gradle/wrapper/gradle-wrapper.jar",new byte[]{42});
        String auto="org.gradle.java.installations.auto-download", daemon="org.gradle.daemon";
        // Each installed control emits a new synthetic project, never edits a previous receipt.
        String name="archives_base_name="+p.modId(), d=daemon+"=false", heap="org.gradle.jvmargs=-Xmx1G", a=auto+"=false";
        List<String> declarations=switch(key) {
            case "without-name" -> List.of(d,heap,a);
            case "without-daemon" -> List.of(name,heap,a);
            case "without-jvmargs" -> List.of(name,d,a);
            case "without-autodownload" -> List.of(name,d,heap);
            case "reordered-properties" -> List.of(a,heap,name,d);
            default -> List.of(name,d,heap,a);
        };
        String gp=String.join("\n",declarations)+"\n";
        gp=switch(key) {
            case "properties" -> gp+"unsupported.test=off\n";
            case "near-key" -> gp+"mod_unrecognized=false\n";
            case "wrong-id" -> gp.replace(p.modId(),"other_id");
            case "auto-true" -> gp.replace(auto+"=false",auto+"=true");
            case "daemon-true" -> gp.replace(daemon+"=false",daemon+"=true");
            case "jvmargs-extra" -> gp.replace("-Xmx1G","-Xmx1G -Xmx2G");
            case "duplicate-key" -> gp+auto+"=false\n";
            case "decoded-duplicate" -> gp+"org.gradle.daem\\u006fn=false\n";
            case "conflicting-key" -> auto+"=true\n"+gp;
            default -> gp;
        };
        if(!key.equals("without-properties-file"))
            out.put("project/gradle.properties",utf(key.equals("receipt-property-budget") ? "#".repeat(65537) : gp));
        if(key.equals("verification-limit")) out.put("project/README.md",new byte[(4<<20)+1]);
        String wp="project/gradle/wrapper/gradle-wrapper.properties";
        if(key.equals("wrapper-duplicate")) out.put(wp,utf(new String(out.get(wp),StandardCharsets.ISO_8859_1)+"\nvalidateDistributionUrl=true\n"));
        var hashes=new TreeMap<String,String>();
        for (var e:out.entrySet()) {
            Path target=w.root().resolve(e.getKey());Files.createDirectories(target.getParent());
            Files.write(target,e.getValue(),StandardOpenOption.CREATE_NEW);
            hashes.put(e.getKey(),ControlAnalyzer.sha(e.getValue()));
        }
        if(key.equals("bad-hash")) hashes.put(jar,"0".repeat(64));
        if(key.equals("short-receipt")) hashes.remove("project/README.md");
        var versions=Map.of("minecraft","26.3","java","25","gradle","9.8.2","loom","1.19.6",
                "loader","0.20.1","fabricApi",key.equals("version")?"0":"0.169.0+26.3");
        return new Built(jar,hashes,versions,1);
    }
}
