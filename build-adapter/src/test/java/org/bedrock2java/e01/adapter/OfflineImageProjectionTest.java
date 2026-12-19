package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Data-only independent check of a release-owned projection, never a Loom cache or build. */
class OfflineImageProjectionTest {
    @TempDir Path temp;
    private static final String DIST = "wrapper/dists/gradle-9.8.2-bin/8wepis63pzuhrlfaiy04bagwu/gradle-9.8.2-bin.zip";
    private static final String MODULE = "caches/modules-2/fixture/module.data";
    private static final String LOOM = "caches/fabric-loom/fixture/mapping.data";
    private static final Map<String,String> DATA = Map.of(
            "gradle-dist", "DIST-BYTES", "module", "MODULE-BYTES", "loom", "LOOM-BYTES");
    private ArtifactCatalog catalog;
    private ArtifactStore.Snapshot snapshot;

    @BeforeEach void prepareInertBytes() throws Exception {
        var dist = URI.create("https://github.com/gradle/gradle-distributions/releases/download/v9.8.2/gradle-9.8.2-bin.zip");
        var testSource = URI.create("https://maven.fabricmc.net/net/fabricmc/e01-fixture.data");
        catalog = new ArtifactCatalog(List.of(pin("gradle-dist", dist), pin("module", testSource), pin("loom", testSource)));
        Path cache = Files.createDirectory(temp.resolve("raw"), PrivatePaths.PRIVATE);
        snapshot = ArtifactStore.prepare(cache, catalog, false, (p, out, budget) ->
                out.write(DATA.get(p.id()).getBytes(StandardCharsets.US_ASCII)), budget());
    }

    private static ArtifactCatalog.Pin pin(String id, URI source) throws Exception {
        byte[] bytes = DATA.get(id).getBytes(StandardCharsets.US_ASCII);
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        return new ArtifactCatalog.Pin(id, bytes.length, digest, source);
    }

    private String reviewed() {
        return "e01-offline-image/v1 REVIEWED " + catalog.fingerprint() + "\n"
                + "gradle-dist " + DIST + "\nmodule " + MODULE + "\nloom " + LOOM + "\n";
    }

    private static Budget budget() { return new Budget(Duration.ofSeconds(5)); }

    @Test void copiesVerifiedObjectsIntoExactlyTheReviewedLocations() throws Exception {
        Path home = Files.createDirectory(temp.resolve("private-home"));
        OfflineImage.parse(reviewed()).materialize(catalog, snapshot, home, budget());
        try (var files = Files.walk(home)) {
            var paths = files.filter(Files::isRegularFile).map(home::relativize).map(Path::toString).sorted().toList();
            assertEquals(List.of(LOOM, MODULE, DIST), paths);
        }
        assertEquals(DATA.get("gradle-dist"), Files.readString(home.resolve(DIST)));
        assertEquals(DATA.get("module"), Files.readString(home.resolve(MODULE)));
        assertEquals(DATA.get("loom"), Files.readString(home.resolve(LOOM)));
        assertFalse(Files.isSameFile(home.resolve(LOOM), snapshot.directory().resolve("loom")));
    }

    @Test void wrongFingerprintOrMissingEntryCannotStageAnyFiles() throws Exception {
        Path home = Files.createDirectory(temp.resolve("private-home"));
        for (String manifest : List.of(reviewed().replace(catalog.fingerprint(), "0".repeat(64)),
                reviewed().replace("module " + MODULE + "\n", ""), "e01-offline-image/v1 INCOMPLETE")) {
            var image = OfflineImage.parse(manifest);
            var error = assertThrows(BuildStop.class, () -> image.materialize(catalog, snapshot, home, budget()));
            assertEquals("CACHE-001", error.code);
            try (var files = Files.list(home)) { assertEquals(0, files.count()); }
        }
    }

    @Test void projectionRehashesPrivateCopiesInsteadOfTrustingEarlierReceipt() throws Exception {
        Path home = Files.createDirectory(temp.resolve("private-home"));
        Path published = snapshot.directory().resolve("module");
        Files.writeString(published, "CHANGED-DATA"); // equal length; old snapshot has the approved fingerprint
        assertEquals(DATA.get("module").length(), Files.size(published));
        var image = OfflineImage.parse(reviewed());
        var error = assertThrows(BuildStop.class, () -> image.materialize(catalog, snapshot, home, budget()));
        assertEquals("CACHE-001", error.code);
        assertEquals("CHANGED-DATA", Files.readString(published)); // never overwrite a differing cache entry
    }
}
