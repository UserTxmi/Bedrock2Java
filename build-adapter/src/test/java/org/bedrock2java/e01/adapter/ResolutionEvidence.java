package org.bedrock2java.e01.adapter;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;

/** Explicit connected data-only series. Never a live Loom test; refuse to run if the release gate is lifted. */
public final class ResolutionEvidence {
    private ResolutionEvidence() {}
    public static void main(String[] args) throws Exception {
        Path tmp=Files.createTempDirectory("e01-resolve-",PrivatePaths.PRIVATE);
        try {
            var catalog=ArtifactCatalog.bundled();
            if(QualifiedControl.hasEntryFor(catalog)) throw new IllegalStateException("Data-only series requires a closed product gate");
            run(tmp,catalog);
        } finally { PrivatePaths.removeOwnTemporary(tmp); }
    }

    static void run(Path temp,ArtifactCatalog catalog) throws Exception {
        String external=System.getenv("E01_VERIFIED_CACHE");
        Path cache=external==null ? Files.createDirectory(temp.resolve("cache"),PrivatePaths.PRIVATE) : Path.of(external);
        Path check=Files.createDirectory(temp.resolve("check"),PrivatePaths.PRIVATE);
        PrivatePaths.validate(new Workspace(check,cache,true));
        try(var entries=Files.list(cache)) { if(entries.findAny().isPresent()) throw new IllegalStateException("Fresh private cache required"); }
        var backend=ServiceLoader.load(Backend.class).findFirst().orElseThrow();
        var plan=Vectors.plan("lima");
        System.out.printf("catalog %s entries=%d%n",catalog.fingerprint(),catalog.pins().size());
        for (var name:List.of("offline-miss","connected-cold","connected-warm","offline-warm")) {
            boolean offline=name.startsWith("offline");
            Path work=Files.createDirectory(temp.resolve(name),PrivatePaths.PRIVATE);
            Instant t=Instant.now();
            var result=backend.build(plan,new Workspace(work,cache,offline));
            if (!(result instanceof Failed f) || !f.generated() || !f.code().equals("CACHE-001")
                    || !f.reason().equals((name.equals("offline-miss") ? BuildStop.cache() : BuildStop.unqualified()).getMessage())
                    || Files.exists(work.resolve("mod"))) throw new IllegalStateException("Unexpected backend result");
            System.out.printf("%s %s..%s backend=%s generated=%s mod=false reason=%s%n",
                    name,t,Instant.now(),f.code(),f.generated(),f.reason());
            if (name.equals("offline-miss")) {
                try (var ls=Files.list(cache)) { if (ls.findAny().isPresent()) throw new IllegalStateException(); }
                continue;
            }
            Path published=cache.resolve("e01-objects-"+catalog.fingerprint());
            var snap=ArtifactStore.inspect(published,catalog,false,new Budget(Duration.ofSeconds(900)));
            var scratch=Files.createTempDirectory(temp,"layout-",PrivatePaths.PRIVATE);
            var inputs=OriginalLayout.materialize(catalog,snap,scratch,new Budget(Duration.ofSeconds(900)));
            System.out.printf("VERIFIED %d raw objects, bytes=%d; fresh home+repo files=%d bytes=%d manifest=%s%n",
                    snap.artifacts(),snap.bytes(),inputs.files(),inputs.bytes(),inputs.manifest());
            for(var rel:List.of(VerifiedCache.DIST_DIR+"/"+VerifiedCache.DIST,
                   "caches/fabric-loom/26.3/"+OriginalLayout.VERSION_FILE,"caches/fabric-loom/26.3/minecraft-client.jar",
                   "caches/fabric-loom/26.3/minecraft-server.jar"))
                if(!VerifiedCache.regular(inputs.home().resolve(rel))) throw new IllegalStateException("Original missing");
            var expected=OriginalLayout.recipe(catalog); var root=inputs.home().getParent();
            var actual=new TreeMap<String,String>();
            try(var tree=Files.walk(root)){
                for(Path path:tree.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).toList()){
                    String key=root.relativize(path).toString(); var pin=expected.get(key);
                    if(pin==null || Files.size(path)!=pin.bytes()) throw new IllegalStateException("Unexpected projected file");
                    var digest=VerifiedCache.digest();
                    try(var in=Files.newInputStream(path)){
                        VerifiedCache.copy(in,java.io.OutputStream.nullOutputStream(),pin.bytes(),digest,new Budget(Duration.ofSeconds(900)));
                    }
                    actual.put(key,VerifiedCache.hex(digest.digest()));
                    if(!pin.sha256().equals(actual.get(key))) throw new IllegalStateException("Bad projection");
                }
            }
            if(!expected.keySet().equals(actual.keySet())) throw new IllegalStateException("Missing projection");
            System.out.println("Independent SHA-256 reread of "+actual.size()+" materialized files PASS");
            PrivatePaths.removeOwnTemporary(scratch);
        }
    }
}
