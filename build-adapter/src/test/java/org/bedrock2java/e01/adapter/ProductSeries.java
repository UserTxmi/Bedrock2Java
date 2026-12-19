package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.List;
import java.util.ServiceLoader;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;

/** Opt-in test-classpath entry point. It never runs on :check and offers no bypass of the production Backend. */
public final class ProductSeries {
    private ProductSeries() {}
    enum Mode { COLD, WARM, OFFLINE }
    static final List<String> SUBJECTS = List.of("ruby", "azure", "lima", "ruby5", "lima3");

    static Plan plan(String name) throws IOException {
        if (!SUBJECTS.contains(name)) throw new IllegalArgumentException("Unknown E01 case");
        if (!name.endsWith("5") && !name.endsWith("3")) return Vectors.plan(name);
        var p = Vectors.plan(name.substring(0, name.length()-1));
        int stack = name.equals("ruby5") ? 5 : 3;
        return new Plan(p.schema(),p.pack(),p.modId(),new Item(p.item().id(),p.item().name(),stack),
                p.origin(),p.png(),p.pngSha256());
    }

    static void checkStartingCache(Path cache, Mode mode, ArtifactCatalog catalog) throws IOException {
        if (mode == Mode.COLD) {
            try (var files=Files.list(cache)) {
                if (files.findAny().isPresent()) throw new IOException("Cold evidence requires an empty private cache");
            }
        } else if (!Files.isDirectory(cache.resolve("e01-objects-"+catalog.fingerprint()), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Warm/offline evidence requires an existing verified-input snapshot");
        }
    }

    public static void main(String[] args) throws Exception {
        if(args.length != 2) throw new IllegalArgumentException("Supply exactly one plan and one cache mode");
        Plan plan = plan(args[0]);
        Mode mode = Mode.valueOf(args[1].toUpperCase(java.util.Locale.ROOT));
        var source = System.getenv("E01_VERIFIED_CACHE");
        if (source == null) throw new IOException("Set E01_VERIFIED_CACHE to an operator-owned private directory");
        Path root = Files.createTempDirectory("e01-r3-case-",PrivatePaths.PRIVATE);
        try {
            var ws = new Workspace(root, Path.of(source), mode == Mode.OFFLINE);
            PrivatePaths.validate(ws); checkStartingCache(ws.cache(),mode,ArtifactCatalog.bundled());
            var providers = ServiceLoader.load(Backend.class).stream().toList();
            if (providers.size()!=1 || !providers.getFirst().type().equals(FabricBackend.class))
                throw new IOException("Expected exactly one installed Fabric Backend");
            Instant before = Instant.now();
            var result = providers.getFirst().get().build(plan,ws);
            if (!(result instanceof Built built)) {
                Failed f=(Failed)result;
                if(Files.exists(root.resolve("mod"))) throw new IOException("Unexpected mod after failure");
                System.out.printf("%s..%s %s %s %s: %s; generated=%s, no Built%n",
                        before,Instant.now(),args[0],mode,f.code(),f.reason(),f.generated());
                throw new IOException("No inspected product receipt");
            }
            // Reads exact copies: versions, all project hashes, JAR and icon, class, ID and stack operands.
            CompiledPlanEvidence.check(root,plan,built);
            var jarHash=built.hashes().get(built.jar());
            System.out.printf("%s..%s %s %s PASS Built jar=%s sha256=%s bytes=%d versions=%s elapsedMs=%d%n",
                    before,Instant.now(),args[0],mode,built.jar(),jarHash,
                    Files.size(root.resolve(built.jar())),new java.util.TreeMap<>(built.versions()),built.elapsedMillis());
            System.out.printf("projectFiles=14 modFiles=1 entrypoint=%s id=%s stack=%d iconSha256=%s%n",
                    org.bedrock2java.fabric.FabricProject.entrypoint(plan),plan.item().id(),plan.item().stack(),plan.pngSha256());
            new java.util.TreeMap<>(built.hashes()).forEach((file,hash)->System.out.println(hash+"  "+file));
        } finally { PrivatePaths.removeOwnTemporary(root); }
    }
}
