package org.bedrock2java.e01.adapter;

import static org.bedrock2java.e01.Ports.Workspace;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;

/** Operator-only observation. No provisioning, network, generation or execution of game bytes. */
public final class PositiveGate {
    public static void main(String[] args) throws Exception {
        if (args.length!=2) throw new IllegalArgumentException("Use private empty probe root and output parent.");
        var work=Path.of(args[0]).toAbsolutePath().normalize();
        var cache=Path.of(args[1]).toAbsolutePath().normalize().resolve(".b2j-cache-v1");
        var catalog=ArtifactCatalog.bundled();
        if (catalog.pins().size()!=269 || catalog.pins().stream().mapToLong(ArtifactCatalog.Pin::bytes).sum()!=369943816L
                || !catalog.fingerprint().equals("94b20051f58813d27b046cc2dc566c53283a841c9c11777ee99fbbefdd1f6145"))
            throw new IllegalStateException("Unexpected original catalog");
        var budget=new Budget(Duration.ofSeconds(240));
        VerifiedCache.jdk(budget);
        System.out.println("Pinned JDK tree and 269 bundled original pins verified; catalog="+catalog.fingerprint());
        if (!Files.isDirectory(cache,LinkOption.NOFOLLOW_LINKS)) {
            System.out.println("BLOCKED: no private operator cache. Nothing downloaded.");System.exit(3);
        }
        PrivatePaths.validate(new Workspace(work,cache,true));
        var dir=cache.resolve("e01-objects-"+catalog.fingerprint());
        if (!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)) {
            System.out.println("BLOCKED: verified original snapshot not supplied. Nothing downloaded.");System.exit(3);
        }
        var checked=ArtifactStore.inspect(dir,catalog,false,budget);
        System.out.println("PASS: "+checked.artifacts()+" original bytesets; totalBytes="+checked.bytes());
    }
}
