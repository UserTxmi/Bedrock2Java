package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.*;
import org.bedrock2java.e01.Ports.Workspace;

/** Internal: callers must pass an exclusively owned project emitted by C1, never an input directory. */
final class IsolatedLoom {
    private IsolatedLoom() {}
    static Path build(Path cleanProject, String modId, Workspace ws, Path scratch, Budget budget)
            throws IOException, InterruptedException {
        // Phase 1 may obtain *only* pinned bytes. Offline misses return before transport or namespace access.
        var catalog = ArtifactCatalog.bundled();
        ArtifactStore.Snapshot objects;
        try (var transport=new OfficialTransport()) {
            objects = ArtifactStore.prepare(ws.cache(), catalog, ws.offline(), transport, budget);
        }
        var image=OfflineImage.bundled();
        image.requireReviewed(catalog,objects);  // before any subprocess, JDK inventory or namespace attempt
        LinuxCapsule.probe(scratch, budget);
        Path jdk = VerifiedCache.jdk(budget);
        Path staged = scratch.resolve("work"), home = scratch.resolve("gradle");
        Files.createDirectory(home, PrivatePaths.PRIVATE);
        image.materialize(catalog,objects,home,budget);
        PrivatePaths.copyProject(cleanProject, staged, budget);
        var result = LinuxCapsule.build(staged, home, jdk, budget);
        if (result.exit() != 0) throw BuildStop.build();
        Path product = staged.resolve("build/libs").resolve(modId + "-0.1.0.jar");
        if (!product.toRealPath().equals(product) || !VerifiedCache.regular(product) || Files.size(product) > (4L << 20))
            throw BuildStop.build();
        return product;
    }
}
