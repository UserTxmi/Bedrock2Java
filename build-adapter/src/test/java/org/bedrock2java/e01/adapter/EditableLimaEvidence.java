package org.bedrock2java.e01.adapter;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.jar.JarFile;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.inspection.ProductionJarInspector;

/** Fixed, live, test-only experiment for a separately authorized capable host. Never accepts a user plan or project. */
public final class EditableLimaEvidence {
    private EditableLimaEvidence() {}
    public static void main(String[] args) throws Exception {
        boolean dataOnly=java.util.Arrays.equals(args,new String[]{"prepare-only"});
        if(!dataOnly && args.length!=0) throw new IllegalArgumentException();
        Path lab=ExternalEditable.path("E01_REBUILD_LAB"), cache=ExternalEditable.path("E01_VERIFIED_CACHE");
        PrivatePaths.validate(new Workspace(lab,cache,true)); // must be a NEW empty private evidence destination
        Path baseline=dir(lab,"reference");
        Plan lima=Vectors.plan("lima");
        if(lima.item().stack()!=12 || !lima.item().id().equals("b2j_demo:lima")) throw mismatch();
        if(dataOnly) {
            // Data-only evidence. A generated baseline is NOT a prior Built or an unchanged rebuild.
            Path source=baseline.resolve("project"), same=lab.resolve("copy-unchanged"), edit=lab.resolve("copy-pila3");
            Path abandoned=Files.createTempDirectory("e01-origin-",PrivatePaths.PRIVATE);
            try {
                Path produced=abandoned.resolve("project");
                org.bedrock2java.fabric.FabricProject.emit(lima,produced);
                PrivatePaths.copyProject(produced,source,new Budget(Duration.ofSeconds(30)));
            } finally {PrivatePaths.removeOwnTemporary(abandoned);}
            if(Files.exists(abandoned)) throw mismatch();
            exportPair(source,same,edit);
            ExternalEditable.run(same,dir(lab,"out-unchanged"),cache,false);
            ExternalEditable.run(edit,dir(lab,"out-pila3"),cache,false);
            verifyOnlyStackChange(source,same,edit);
            System.out.println("PASS preparation of two external copies (one Java operand edit); "
                    +"no product baseline, no Loom, no JAR or receipt.");
            return;
        }
        var providers=ServiceLoader.load(Backend.class).stream().toList();
        if(providers.size()!=1) throw mismatch();
        var start=Instant.now();
        Result result=providers.getFirst().get().build(lima,new Workspace(baseline,cache,true));
        if(!(result instanceof Built receipt)) {
            if(result instanceof Failed f) System.out.println("Baseline unavailable: "+f.code()+" generated="+f.generated());
            throw new IOException("No verified product baseline; neither external build is counted");
        }
        CompiledPlanEvidence.check(baseline,lima,receipt);
        var original=ProductionJarInspector.inventory(baseline);
        Path source=baseline.resolve("project"), baselineJar=baseline.resolve(receipt.jar());
        Path same=lab.resolve("copy-unchanged"), edit=lab.resolve("copy-pila3");
        // No second Backend invocation. Everything below derives from actual external files.
        exportPair(source,same,edit);
        Path rebuilt=ExternalEditable.run(same,dir(lab,"out-unchanged"),cache,true);
        inspect(rebuilt,lima);
        if(Files.mismatch(baselineJar,rebuilt)!=-1) throw new IOException("Unchanged JAR differs from verified baseline");
        System.out.printf("%s PASS unchanged bytes=%d SHA256=%s ID=%s stack=12%n",Instant.now(),
                Files.size(rebuilt),ExternalEditable.sha(rebuilt),lima.item().id());
        Path edited=ExternalEditable.run(edit,dir(lab,"out-pila3"),cache,true);
        // Expected plan below is an assertion for the JAR inspector only; not used for generation or compilation.
        var expected=new Plan(lima.schema(),lima.pack(),lima.modId(),
                new Item(lima.item().id(),lima.item().name(),3),lima.origin(),lima.png(),lima.pngSha256());
        inspect(edited,expected);
        if(Files.mismatch(baselineJar,edited)==-1 || !original.equals(ProductionJarInspector.inventory(baseline)))
            throw mismatch();
        verifyOnlyStackChange(source,same,edit);
        System.out.printf("%s..%s PASS edited bytes=%d SHA256=%s ID=%s stack=3 icon=%s original=%s unchanged%n",
                start,Instant.now(),Files.size(edited),ExternalEditable.sha(edited),lima.item().id(),
                lima.pngSha256(),receipt.hashes().get(receipt.jar()));
    }
    static void exportPair(Path source,Path same,Path edit) throws Exception {
        var budget=new Budget(Duration.ofSeconds(30));
        var s=ExternalEditable.inspect(source);
        PrivatePaths.copyProject(source,same,budget);
        PrivatePaths.copyProject(source,edit,budget);
        if(!s.equals(ExternalEditable.inspect(same)) || !s.equals(ExternalEditable.inspect(edit))) throw mismatch();
        Path java=edit.resolve(s.javaFile());
        String before=Files.readString(java), token=".stacksTo(12)";
        if(before.indexOf(token)<0 || before.indexOf(token)!=before.lastIndexOf(token)) throw mismatch();
        Files.writeString(java,before.replace(token,".stacksTo(3)"),StandardOpenOption.TRUNCATE_EXISTING);
        verifyOnlyStackChange(source,same,edit);
    }
    static void verifyOnlyStackChange(Path source,Path same,Path edit) throws Exception {
        var initial=ExternalEditable.inspect(source);
        var copy=ExternalEditable.inspect(same);
        var modified=ExternalEditable.inspect(edit);
        var delta=new TreeSet<>(modified.manifest().keySet());
        delta.removeIf(k->modified.manifest().get(k).equals(initial.manifest().get(k)));
        if(!initial.equals(copy) || !delta.equals(Set.of(initial.javaFile())) ||
                !modified.manifest().keySet().equals(initial.manifest().keySet())) throw mismatch();
        String original=Files.readString(source.resolve(initial.javaFile())), token=".stacksTo(12)";
        if(original.indexOf(token)<0 || original.indexOf(token)!=original.lastIndexOf(token) ||
                !Files.readString(edit.resolve(initial.javaFile())).equals(original.replace(token,".stacksTo(3)"))) throw mismatch();
    }
    private static void inspect(Path jar,Plan expected) throws Exception {
        ProductionJarInspector.inspect(jar,expected);
        String member="org/bedrock2java/generated/"+expected.modId()+"/ConvertedMod.class";
        try(var zip=new JarFile(jar.toFile(),false); var in=zip.getInputStream(zip.getJarEntry(member))) {
            CompiledPlanEvidence.checkCompiledArguments(in.readNBytes(16385),expected);
        }
    }
    private static Path dir(Path parent,String name) throws IOException {
        return Files.createDirectory(parent.resolve(name),PrivatePaths.PRIVATE);
    }
    private static IOException mismatch() {return new IOException("Editable comparison or evidence mismatch");}
}
