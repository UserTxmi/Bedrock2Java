package org.bedrock2java.e01.adapter;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.bedrock2java.e01.Ports.*;


/** Explicit data-only series. No Backend, host probe, process launch or product qualification is reachable. */
public final class ResolutionEvidence {
    private ResolutionEvidence() {}
    public static void main(String[] args) throws Exception {
        Path tmp=Files.createTempDirectory("e01-resolve-",PrivatePaths.PRIVATE);
        try {
            var catalog=ArtifactCatalog.bundled();
            run(tmp,catalog);
        } finally { PrivatePaths.removeOwnTemporary(tmp); }
    }

    static void run(Path temp,ArtifactCatalog catalog) throws Exception {
        String external=System.getenv("E01_VERIFIED_CACHE");
        Path cache=external==null ? Files.createDirectory(temp.resolve("cache"),PrivatePaths.PRIVATE) : Path.of(external);
        Path check=Files.createDirectory(temp.resolve("check"),PrivatePaths.PRIVATE);
        PrivatePaths.validate(new Workspace(check,cache,true));
        try(var entries=Files.list(cache)) { if(entries.findAny().isPresent()) throw new IllegalStateException("Fresh private cache required"); }
        System.out.printf("catalog %s entries=%d%n",catalog.fingerprint(),catalog.pins().size());
        for (var name:List.of("offline-miss","connected-cold","connected-warm","offline-warm")) {
            boolean offline=name.startsWith("offline");
            Path work=Files.createDirectory(temp.resolve(name),PrivatePaths.PRIVATE);
            Instant t=Instant.now();
            var ws=new Workspace(work,cache,offline);
            PrivatePaths.validate(ws);
            Path scratch=Files.createTempDirectory(temp,"layout-",PrivatePaths.PRIVATE);
            IsolatedLoom.Prepared prepared;
            var budget=new Budget(Duration.ofSeconds(900));
            try {
                prepared=IsolatedLoom.prepare(ws,scratch,budget);
            } catch (BuildStop rejected) {
                if (!name.equals("offline-miss") || !"CACHE-001".equals(rejected.code)
                        || !BuildStop.cache().getMessage().equals(rejected.getMessage())) throw rejected;
                try (var ls=Files.list(cache)) { if (ls.findAny().isPresent()) throw new AssertionError("Cache changed"); }
                System.out.printf("%s %s..%s PASS expected CACHE-001; data only%n",name,t,Instant.now());
                continue;
            }
            if(name.equals("offline-miss")) throw new AssertionError("Accepted empty offline cache");
            if(!catalog.fingerprint().equals(prepared.catalog().fingerprint())) throw new AssertionError("Unexpected catalog");
            var inputs=prepared.originals();
            var raw=cache.resolve("e01-objects-"+catalog.fingerprint());
            var snap=ArtifactStore.inspect(raw,catalog,false,budget);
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
                        VerifiedCache.copy(in,java.io.OutputStream.nullOutputStream(),pin.bytes(),digest,budget);
                    }
                    actual.put(key,VerifiedCache.hex(digest.digest()));
                    if(!pin.sha256().equals(actual.get(key))) throw new IllegalStateException("Bad projection");
                }
            }
            if(!expected.keySet().equals(actual.keySet())) throw new IllegalStateException("Missing projection");
            budget.check();
            System.out.printf("%s %s..%s PASS verified preparation only (no process)%n",name,t,Instant.now());
            System.out.println("Independent SHA-256 reread of "+actual.size()+" materialized files PASS");
            PrivatePaths.removeOwnTemporary(scratch);
        }
    }
}
