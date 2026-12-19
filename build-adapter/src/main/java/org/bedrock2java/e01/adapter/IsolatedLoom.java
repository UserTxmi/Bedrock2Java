package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.*;
import org.bedrock2java.e01.Ports.Workspace;

/** No process and no tool execution during retrieval or materialization. Only trusted C-generated projects. */
final class IsolatedLoom {
    record Prepared(ArtifactCatalog catalog,OriginalLayout.Original originals) {}
    private IsolatedLoom() {}
    static Prepared prepare(Workspace ws,Path scratch,Budget budget) throws IOException,InterruptedException {
        var catalog=ArtifactCatalog.bundled();
        ArtifactStore.Snapshot objects;
        if(ws.offline()) {
            // Offline preparation has no network-capable transport, even in an otherwise connected parent.
            objects=ArtifactStore.prepare(ws.cache(),catalog,true,(pin,out,time)->{throw BuildStop.cache();},budget);
        } else try (var transport=new OfficialTransport()) {
            objects=ArtifactStore.prepare(ws.cache(),catalog,false,transport,budget);
        }
        return new Prepared(catalog,OriginalLayout.materialize(catalog,objects,scratch,budget));
    }
    static Path build(Path cleanProject,String modId,Workspace ws,Path scratch,Budget budget)
            throws IOException,InterruptedException {
        var prepared=prepare(ws,scratch,budget);
        Path staged=stage(cleanProject,prepared.catalog(),scratch,budget);
        QualifiedControl.require(prepared.catalog(),prepared.originals());
        LinuxCapsule.probe(scratch,budget);
        Path jdk=VerifiedCache.jdk(budget);
        var result=LinuxCapsule.build(staged,prepared.originals(),jdk,budget);
        if(result.exit()!=0) throw BuildStop.build();
        Path product=staged.resolve("build/libs").resolve(modId+"-0.1.0.jar");
        if (!product.toRealPath().equals(product) || !VerifiedCache.regular(product) || Files.size(product)>(4L<<20))
            throw BuildStop.build();
        return product;
    }

    static Path stage(Path trustedCleanProject,ArtifactCatalog catalog,Path scratch,Budget budget) throws IOException,InterruptedException {
        Path staged=scratch.resolve("work");
        PrivatePaths.copyProject(trustedCleanProject,staged,budget);
        for (var pin:java.util.Map.of("gradle-wrapper.jar","3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98",
                "gradle-wrapper.properties","62779c1edca4389b50577428c5cab724a2ddd3ea4cac0685ce48bab709cce6c6").entrySet()) {
            Path file=staged.resolve("gradle/wrapper").resolve(pin.getKey());
            if (!VerifiedCache.regular(file) || Files.size(file)>131072 ||
                    !VerifiedCache.hex(VerifiedCache.digest().digest(Files.readAllBytes(file))).equals(pin.getValue()))
                throw BuildStop.cache();
        }
        // Never change the editable project. All external Maven repositories declared by the trusted,
        // pinned Loom plugin see the *same* immutable local input set. Preserve Loom's generated file repos.
        Files.writeString(staged.resolve("build.gradle"),"""

                repositories.withType(org.gradle.api.artifacts.repositories.MavenArtifactRepository).all { r ->
                    if (r.url != null && (r.url.scheme == 'https' || r.url.scheme == 'http')) {
                        r.setUrl(uri('/repository'))
                        r.setArtifactUrls([])
                        r.metadataSources { gradleMetadata(); mavenPom() }
                    }
                }
                repositories.maven {
                    name = 'E01VerifiedOriginals'
                    url = uri('/repository')
                    metadataSources { gradleMetadata(); mavenPom() }
                }
                repositories.maven {
                    name = 'E01MojangExactJars'
                    url = uri('/repository')
                    metadataSources { artifact() }
                    content {
                %s
                    }
                }
                loom { customMinecraftMetadata.set('%s') }
                """.formatted(mojangContent(catalog),OriginalLayout.VERSION_URL),StandardOpenOption.APPEND);
        return staged;
    }
    private static String mojangContent(ArtifactCatalog catalog) throws BuildStop {
        var filters=new java.util.TreeSet<String>();
        for(var pin:catalog.pins()) if (pin.origin().getHost().equals("libraries.minecraft.net")) {
            String[] a=pin.origin().getRawPath().substring(1).split("/");
            if(a.length<4) throw BuildStop.incompleteCatalog();
            String g=String.join(".",java.util.Arrays.copyOf(a,a.length-3));
            filters.add("        includeVersion('"+g+"', '"+a[a.length-3]+"', '"+a[a.length-2]+"')");
        }
        return String.join("\n",filters);
    }
}
