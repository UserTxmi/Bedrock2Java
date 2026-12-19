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
            var empty=new ArtifactStore.Snapshot(tmp,catalog.fingerprint(),0,0,false);
            try { OfflineImage.bundled().requireReviewed(catalog,empty); }
            catch (BuildStop expected) {
                run(tmp,catalog);
                return;
            }
            throw new IllegalStateException("This probe is for the partial catalog only");
        } finally { PrivatePaths.removeOwnTemporary(tmp); }
    }

    static void run(Path temp,ArtifactCatalog catalog) throws Exception {
        Path cache=Files.createDirectory(temp.resolve("cache"),PrivatePaths.PRIVATE);
        var backend=ServiceLoader.load(Backend.class).findFirst().orElseThrow();
        var plan=Vectors.plan("lima");
        System.out.printf("catalog %s entries=%d%n",catalog.fingerprint(),catalog.pins().size());
        for (var name:List.of("offline-miss","connected-cold","connected-warm","offline-warm")) {
            boolean offline=name.startsWith("offline");
            Path work=Files.createDirectory(temp.resolve(name),PrivatePaths.PRIVATE);
            Instant t=Instant.now();
            var result=backend.build(plan,new Workspace(work,cache,offline));
            if (!(result instanceof Failed f) || !f.generated() || !f.code().equals("CACHE-001")
                    || Files.exists(work.resolve("mod"))) throw new IllegalStateException("Unexpected backend result");
            System.out.printf("%s %s..%s backend=%s generated=%s mod=false reason=%s%n",
                    name,t,Instant.now(),f.code(),f.generated(),f.reason());
            if (name.equals("offline-miss")) {
                try (var ls=Files.list(cache)) { if (ls.findAny().isPresent()) throw new IllegalStateException(); }
                continue;
            }
            Path published=cache.resolve("e01-objects-"+catalog.fingerprint());
            var snap=ArtifactStore.inspect(published,catalog,false,new Budget(Duration.ofSeconds(900)));
            System.out.printf("VERIFIED %d official objects, bytes=%d%n",snap.artifacts(),snap.bytes());
        }
    }
}
