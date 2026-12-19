package org.bedrock2java.e01.adapter;

import java.nio.file.*;
import java.time.*;
import java.util.ServiceLoader;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;

/** Deliberate omission/one-byte change in a disposable deep copy of verified official data, never in the source. */
public final class OriginalIntegrityEvidence {
    private OriginalIntegrityEvidence() {}
    public static void main(String[] args) throws Exception {
        var catalog=ArtifactCatalog.bundled(); String name="e01-objects-"+catalog.fingerprint();
        String source=System.getenv("E01_VERIFIED_CACHE");
        if(source==null) throw new IllegalArgumentException("A prepared private E01_VERIFIED_CACHE is required");
        Path tmp=Files.createTempDirectory("e01-integrity-",PrivatePaths.PRIVATE);
        var budget=new Budget(Duration.ofSeconds(900));
        try {
            Path work=Files.createDirectory(tmp.resolve("check"),PrivatePaths.PRIVATE);
            Path cache=Path.of(source); PrivatePaths.validate(new Workspace(work,cache,true));
            var original=ArtifactStore.inspect(cache.resolve(name),catalog,false,budget);
            Path copy=Files.createDirectory(tmp.resolve("copy"),PrivatePaths.PRIVATE);
            Path snapshot=Files.createDirectory(copy.resolve(name),PrivatePaths.PRIVATE);
            for(var pin:catalog.pins())
                VerifiedCache.verifiedCopy(original.directory().resolve(pin.id()),snapshot.resolve(pin.id()),
                        pin.sha256(),pin.bytes(),budget);
            var selected=catalog.pins().stream().filter(p->p.origin().getPath().endsWith("/annotations-26.0.2.pom"))
                    .findFirst().orElseThrow();
            Path candidate=snapshot.resolve(selected.id()),away=tmp.resolve("held-aside");
            Files.move(candidate,away);
            run(tmp,copy,"omitted",budget);
            if(Files.exists(candidate)) throw new AssertionError("Unrequested repair");
            Files.move(away,candidate);
            byte[] changed=Files.readAllBytes(candidate); changed[changed.length/2]^=1; Files.write(candidate,changed);
            run(tmp,copy,"altered-same-size",budget);
            if(!java.util.Arrays.equals(changed,Files.readAllBytes(candidate))) throw new AssertionError("Replaced input");
            var untouched=ArtifactStore.inspect(cache.resolve(name),catalog,false,budget);
            System.out.printf("%s source unchanged: %s %d verified entries (%d bytes). No subprocess or Loom.%n",
                    Instant.now(),untouched.catalog(),untouched.artifacts(),untouched.bytes());
        } finally { PrivatePaths.removeOwnTemporary(tmp); }
    }
    private static void run(Path temp,Path cache,String label,Budget budget) throws Exception {
        budget.check();
        var root=Files.createDirectory(temp.resolve(label),PrivatePaths.PRIVATE);
        var before=Instant.now();
        var result=ServiceLoader.load(Backend.class).findFirst().orElseThrow().build(Vectors.plan("lima"),
                new Workspace(root,cache,true));
        if(!(result instanceof Failed f) || !"CACHE-001".equals(f.code()) || !f.generated()
                || !BuildStop.cache().getMessage().equals(f.reason()) || Files.exists(root.resolve("mod")))
            throw new AssertionError("Expected verified input rejection");
        System.out.printf("%s %s..%s PASS expected CACHE-001 generated=true mod=false%n",label,before,Instant.now());
    }
}
