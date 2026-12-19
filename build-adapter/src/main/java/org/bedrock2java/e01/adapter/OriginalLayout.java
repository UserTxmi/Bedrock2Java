package org.bedrock2java.e01.adapter;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;

/** Data only. Derive Maven paths from checked-in origins; never copy a mutable Gradle home or its metadata. */
final class OriginalLayout {
    static final String VERSION_URL = "https://piston-meta.mojang.com/v1/packages/8a56e718e635b6285e362744be29149f3402cc6c/26.3.json";
    static final String LOOM_DIR = "gradle/caches/fabric-loom/26.3/";
    static final String VERSION_FILE = "minecraft_info_" + Integer.toHexString(VERSION_URL.hashCode()) + ".json";
    record Original(Path home,Path repository,String manifest,int files,long bytes) {}
    private OriginalLayout() {}

    static Original materialize(ArtifactCatalog catalog,ArtifactStore.Snapshot snapshot,Path scratch,Budget budget)
            throws IOException,InterruptedException {
        if (!catalog.fingerprint().equals(snapshot.catalog()) || snapshot.artifacts()!=catalog.pins().size())
            throw BuildStop.cache();
        // These names are fixed by our code; scratch is exclusively owned and newly allocated for this invocation.
        Path container=scratch.resolve("originals");
        budget.check();
        var files=recipe(catalog);
        Files.createDirectory(container,PrivatePaths.PRIVATE);
        boolean complete=false;
        try {
            Original out=writeFiles(container,files,snapshot,budget);
            complete=true;
            return out;
        } finally { if (!complete) PrivatePaths.removeOwnTemporary(container); }
    }

    private static Original writeFiles(Path container,SortedMap<String,ArtifactCatalog.Pin> files,
            ArtifactStore.Snapshot snapshot,Budget budget) throws IOException,InterruptedException {
        var manifest=VerifiedCache.digest();
        long total=0;
        for (var row:files.entrySet()) {
            budget.check();
            var pin=row.getValue(); String dest=row.getKey();
            Path target=container.resolve(dest);
            Files.createDirectories(target.getParent());
            Path source=snapshot.directory().resolve(pin.id());
            if (!VerifiedCache.regular(source) || Files.size(source)!=pin.bytes()) throw BuildStop.cache();
            VerifiedCache.verifiedCopy(source,target,pin.sha256(),pin.bytes(),budget);
            if (dest.startsWith("repository/")) Files.setPosixFilePermissions(target,PosixFilePermissions.fromString("r--------"));
            total+=pin.bytes();
            manifest.update((pin.sha256()+" "+pin.bytes()+" "+dest+"\n").getBytes(StandardCharsets.US_ASCII));
        }
        try(var tree=Files.walk(container.resolve("repository"))) {
            for(var d:tree.filter(Files::isDirectory).sorted(Comparator.reverseOrder()).toList()) {
                budget.check();
                Files.setPosixFilePermissions(d,PosixFilePermissions.fromString("r-x------"));
            }
        }
        // In the capsule, the entire repository (directories included) is bound read-only. Home is writable
        // for generated Gradle metadata, wrapper installation and derived Loom data, and is never imported or reused.
        return new Original(container.resolve("gradle"),container.resolve("repository"),VerifiedCache.hex(manifest.digest()),
                files.size(),total);
    }

    static SortedMap<String,ArtifactCatalog.Pin> recipe(ArtifactCatalog catalog) throws BuildStop {
        var destinations=new TreeMap<String,ArtifactCatalog.Pin>();
        for (var pin:catalog.pins()) {
            String dest=switch(pin.id()) {
                case "gradle-dist" -> "gradle/"+VerifiedCache.DIST_DIR+"/"+VerifiedCache.DIST;
                case "mc-version" -> {
                    if (!VERSION_URL.equals(pin.origin().toASCIIString())) throw BuildStop.incompleteCatalog();
                    yield LOOM_DIR+VERSION_FILE;
                }
                case "mc-client" -> LOOM_DIR+"minecraft-client.jar";
                case "mc-server" -> LOOM_DIR+"minecraft-server.jar";
                default -> "repository/"+mavenPath(pin.origin());
            };
            var other=destinations.putIfAbsent(dest,pin);
            if (other!=null && (other.bytes()!=pin.bytes() || !other.sha256().equals(pin.sha256())))
                throw BuildStop.incompleteCatalog();
        }
        var values=destinations.values().stream().map(ArtifactCatalog.Pin::id).collect(java.util.stream.Collectors.toSet());
        if (!values.containsAll(Set.of("gradle-dist","mc-version","mc-client","mc-server"))
                || destinations.keySet().stream().noneMatch(k->k.startsWith("repository/")))
            throw BuildStop.incompleteCatalog();
        return Collections.unmodifiableSortedMap(destinations);
    }

    private static String mavenPath(URI source) throws BuildStop {
        String p=source.getRawPath();
        switch (source.getHost()) {
            case "maven.fabricmc.net","libraries.minecraft.net" -> p=p.substring(1);
            case "repo.maven.apache.org" -> {
                if (!p.startsWith("/maven2/")) throw BuildStop.incompleteCatalog();
                p=p.substring(8);
            }
            default -> throw BuildStop.incompleteCatalog();
        }
        String[] parts=p.split("/",-1);
        if (p.length()>768 || parts.length<4 || parts.length>24) throw BuildStop.incompleteCatalog();
        for(String part:parts)
            if (!part.matches("[a-zA-Z0-9_+.-]{1,190}") || part.equals(".") || part.equals(".."))
                throw BuildStop.incompleteCatalog();
        if (!(p.endsWith(".jar")||p.endsWith(".pom")||p.endsWith(".module"))) throw BuildStop.incompleteCatalog();
        return p;
    }
}
