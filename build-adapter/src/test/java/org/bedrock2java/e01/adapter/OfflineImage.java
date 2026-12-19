package org.bedrock2java.e01.adapter;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Second, release-owned approval: which verified objects form an executable offline cache and where.
 * A partial set of official JARs alone says nothing about Loom's derived inputs or Gradle metadata. */
final class OfflineImage {
    private final String reviewedCatalog;
    private final Map<String,String> destinations;

    private OfflineImage(String reviewedCatalog, Map<String,String> destinations) {
        this.reviewedCatalog=reviewedCatalog; this.destinations=Map.copyOf(destinations);
    }
    static OfflineImage bundled() throws IOException {
        try (var in=OfflineImage.class.getResourceAsStream("offline-image.v1")) {
            if (in==null) throw BuildStop.incompleteCatalog();
            byte[] bytes=in.readNBytes(131073);
            if (bytes.length>131072) throw BuildStop.incompleteCatalog();
            return parse(new String(bytes,StandardCharsets.US_ASCII));
        }
    }
    static OfflineImage parse(String text) throws BuildStop {
        var rows=text.lines().filter(l->!l.isBlank()&&!l.startsWith("#")).toList();
        if (rows.isEmpty()) throw BuildStop.incompleteCatalog();
        if (rows.equals(List.of("e01-offline-image/v1 INCOMPLETE"))) return new OfflineImage("",Map.of());
        String[] head=rows.getFirst().split(" ",-1);
        if (head.length!=3 || !head[0].equals("e01-offline-image/v1") || !head[1].equals("REVIEWED")
                || !head[2].matches("[0-9a-f]{64}")) throw BuildStop.incompleteCatalog();
        var paths=new LinkedHashMap<String,String>(); var unique=new HashSet<String>();
        for (String line:rows.subList(1,rows.size())) {
            String[] parts=line.split(" ",-1);
            if (parts.length!=2 || !parts[0].matches("[a-z][a-z0-9-]{0,63}") || !safe(parts[1])
                    || !unique.add(parts[1]) || paths.put(parts[0],parts[1])!=null) throw BuildStop.incompleteCatalog();
        }
        return new OfflineImage(head[2],paths);
    }
    private static boolean safe(String path) {
        if (path.equals(VerifiedCache.DIST_DIR+"/"+VerifiedCache.DIST)) return true;
        if (!(path.startsWith("caches/modules-2/") || path.startsWith("caches/fabric-loom/"))
                || path.length()>768 || path.split("/",-1).length>20) return false;
        for (String part:path.split("/",-1))
            if (!part.matches("[a-zA-Z0-9@_+=.,-]{1,190}") || part.equals(".") || part.equals("..")) return false;
        return true;
    }
    void requireReviewed(ArtifactCatalog pins,ArtifactStore.Snapshot snapshot) throws BuildStop {
        if (!reviewedCatalog.equals(pins.fingerprint()) || !reviewedCatalog.equals(snapshot.catalog())
                || !destinations.keySet().equals(pins.pins().stream().map(ArtifactCatalog.Pin::id)
                        .collect(java.util.stream.Collectors.toSet()))
                || !Objects.equals(destinations.get("gradle-dist"),VerifiedCache.DIST_DIR+"/"+VerifiedCache.DIST)
                || destinations.values().stream().noneMatch(p->p.startsWith("caches/modules-2/"))
                || destinations.values().stream().noneMatch(p->p.startsWith("caches/fabric-loom/")))
            throw BuildStop.incompleteCatalog();
    }
    void materialize(ArtifactCatalog catalog,ArtifactStore.Snapshot snapshot,Path freshHome,Budget budget)
            throws IOException,InterruptedException {
        requireReviewed(catalog,snapshot);
        // freshHome is a fresh private directory under this invocation's scratch, never the shared raw store.
        for (var pin:catalog.pins()) {
            budget.check();
            Path out=freshHome.resolve(destinations.get(pin.id()));
            Files.createDirectories(out.getParent());
            VerifiedCache.verifiedCopy(snapshot.directory().resolve(pin.id()),out,pin.sha256(),pin.bytes(),budget);
        }
    }
}
