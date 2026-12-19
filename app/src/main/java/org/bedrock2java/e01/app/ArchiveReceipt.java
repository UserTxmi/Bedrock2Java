package org.bedrock2java.e01.app;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;
import java.util.zip.*;
import org.bedrock2java.e01.Ports.Plan;
import static org.bedrock2java.e01.app.Receipts.*;

/** Structural, non-executing verification. Neither archive entries nor metadata supply filesystem paths. */
final class ArchiveReceipt {
    private ArchiveReceipt() {}
    private static final int MAX_FILE=4<<20, MAX_TOTAL=16<<20;
    private static void budget(boolean within) throws IOException {
        if(!within) throw new Boundaries.Failure("LIMIT-001");
    }
    static void check(byte[] binary, Map<String,byte[]> project, Plan plan, ProjectLayout layout, Path privateStage) throws IOException {
        // ZipFile validates the central directory. Independently compare the local records to it.
        var modes=PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"));
        final Path scratch;
        try { scratch=Files.createTempFile(privateStage,"b2j-verified-archive-",".tmp",modes); }
        catch (IOException failure) { throw storage(failure); }
        try {
            try { Files.write(scratch,binary,StandardOpenOption.TRUNCATE_EXISTING); }
            catch (IOException failure) { throw storage(failure); }
            Map<String,byte[]> members=new TreeMap<>();
            Set<String> directories=new HashSet<>();
            int count=0; long total=0;
            try(var zip=new ZipFile(scratch.toFile())) {
                Set<String> names=new HashSet<>();
                for(var sequence=zip.entries();sequence.hasMoreElements();) {
                    var e=sequence.nextElement();
                    String name=e.getName();
                    budget(++count<=256); need(names.add(name.toLowerCase(Locale.ROOT)) && safeName(name));
                    if(e.isDirectory()) { need(e.getSize()==0 && directories.add(name));continue; }
                    long size=e.getSize();
                    need(size>=0); budget(size<=MAX_FILE && (total+=size)<=MAX_TOTAL);
                    byte[] data;
                    try(InputStream in=zip.getInputStream(e)) { data=in.readNBytes((int)size+1); }
                    need(data.length==size && crc(data)==e.getCrc());
                    members.put(name,data);
                }
            }
            // Local-only, duplicate or differently encoded entries must not escape the manifest.
            try(var local=new ZipInputStream(new ByteArrayInputStream(binary))) {
                var seen=new HashSet<String>(); var seenDirectories=new HashSet<String>(); int entries=0;
                for (ZipEntry e;(e=local.getNextEntry())!=null;) {
                    String n=e.getName();budget(++entries<=256);need(safeName(n));
                    if(e.isDirectory()) {need(local.read()==-1 && directories.contains(n) && seenDirectories.add(n));continue;}
                    byte[] expected=members.get(n); need(expected!=null && seen.add(n));
                    need(Arrays.equals(expected,local.readNBytes(expected.length+1)));
                }
                need(entries==count && seen.equals(members.keySet()) && seenDirectories.equals(directories));
                for (String directory:directories) need(members.keySet().stream().anyMatch(n->n.startsWith(directory)));
            }
            for(String asset:layout.assets())
                need(Arrays.equals(project.get(layout.resources()+asset),members.get(asset)));
            need(digest(members.get(layout.icon())).equals(plan.pngSha256()) &&
                    Arrays.equals(members.get(layout.icon()),plan.png().data()));
            var meta=JSON.readTree(members.get("fabric.mod.json"));
            need(meta.path("schemaVersion").isInt() && meta.path("schemaVersion").intValue()==1 &&
                    plan.modId().equals(meta.path("id").asText()) && "0.1.0".equals(meta.path("version").asText()));
            var main=meta.path("entrypoints").path("main");need(main.isArray() && !main.isEmpty());
            for (var e:main) {
                String name=e.isTextual()?e.asText():e.path("value").asText();
                need(name.matches("(?:[A-Za-z_$][A-Za-z0-9_$]*[.])*[A-Za-z_$][A-Za-z0-9_$]*"));
                String internal=name.replace('.','/');
                need(project.containsKey("project/src/main/java/"+internal+".java"));
                byte[] cls=members.get(internal+".class");
                need(cls!=null && cls.length>=10 && cls[0]==(byte)0xca && cls[1]==(byte)0xfe &&
                    cls[2]==(byte)0xba && cls[3]==(byte)0xbe && cls[6]==0 && Byte.toUnsignedInt(cls[7])==69);
                var classFile=java.lang.classfile.ClassFile.of().parse(cls);
                need(classFile.thisClass().asInternalName().equals(internal));
            }
            for(String n:members.keySet()) need(layout.assets().contains(n) ||
                n.matches("(?:[A-Za-z_$][A-Za-z0-9_$]*/)*[A-Za-z_$][A-Za-z0-9_$]*[.]class") ||
                n.equals("META-INF/MANIFEST.MF") || n.matches("(?:META-INF/)?(?:LICENSE|NOTICE)(?:[.](?:txt|md))?"));
            for(var entry:members.entrySet()) {
                if(!entry.getKey().endsWith(".class")) continue;
                String logical=entry.getKey().substring(0,entry.getKey().length()-6);
                var type=java.lang.classfile.ClassFile.of().parse(entry.getValue());
                need(type.majorVersion()==69 && type.thisClass().asInternalName().equals(logical));
                int cut=logical.indexOf('$');
                String unit=cut<0?logical:logical.substring(0,cut);
                need(project.containsKey("project/src/main/java/"+unit+".java"));
            }
            String prefix="assets/"+layout.namespace()+"/";
            var itemDefinition=JSON.readTree(members.get(prefix+"items/"+layout.item()+".json")).path("model");
            need("minecraft:model".equals(itemDefinition.path("type").asText()) &&
                (layout.namespace()+":item/"+layout.item()).equals(itemDefinition.path("model").asText()));
            var model=JSON.readTree(members.get(prefix+"models/item/"+layout.item()+".json"));
            need(("minecraft:item/generated".equals(model.path("parent").asText()) ||
                "item/generated".equals(model.path("parent").asText())) &&
                (layout.namespace()+":item/"+layout.item()).equals(model.path("textures").path("layer0").asText()));
            var lang = JSON.readTree(members.get("assets/"+layout.namespace()+"/lang/en_us.json"));
            need(plan.item().name().equals(lang.path("item."+layout.namespace()+"."+layout.item()).asText()));
        } catch (FileSystemException | FileNotFoundException failure) {
            throw storage(failure);
        } finally {
            try { Files.deleteIfExists(scratch); }
            catch (IOException failure) { throw storage(failure); }
        }
    }
    private static IOException storage(IOException failure) {
        return failure instanceof InterruptedIOException ? failure : new Boundaries.Failure("IO-001");
    }
    private static boolean safeName(String name) {
        if(name==null || name.isEmpty() || name.length()>768 || name.startsWith("/") ||
                name.indexOf('\\')>=0 || name.contains(":")) return false;
        int parts=0;
        for(String part:name.replaceFirst("/$","").split("/",-1))
            if (++parts>24 || !part.matches("[A-Za-z0-9_$+@-][A-Za-z0-9_.$+@-]{0,139}")) return false;
        return true;
    }
    private static long crc(byte[] data) { var check=new CRC32();check.update(data);return check.getValue(); }
}
