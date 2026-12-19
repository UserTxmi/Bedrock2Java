package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CacheTest {
    @TempDir Path temp;
    static Budget budget() { return new Budget(Duration.ofSeconds(5)); }
    Path sample(String name) throws Exception {
        Path f = Files.createTempFile(temp,"seed",".zip");
        try (var z = new ZipOutputStream(Files.newOutputStream(f))) {
            z.putNextEntry(new ZipEntry(name)); z.write(new byte[]{1,2,3}); z.closeEntry();
        } return f;
    }
    @Test void priorIndependentDigestAndSeedAllowlist() throws Exception {
        var seed = sample("caches/modules-2/files-2.1/example/data");
        Path accepted = temp.resolve("checked");
        String digest = VerifiedCache.hex(VerifiedCache.digest().digest(Files.readAllBytes(seed)));
        VerifiedCache.verifiedCopy(seed,accepted,digest,10000,budget());
        Path home = Files.createDirectory(temp.resolve("scoped"));
        VerifiedCache.unpackSeed(accepted,home,budget());
        assertArrayEquals(new byte[]{1,2,3},Files.readAllBytes(home.resolve("caches/modules-2/files-2.1/example/data")));
        assertEquals("CACHE-001",assertThrows(BuildStop.class,() ->
                VerifiedCache.verifiedCopy(seed,temp.resolve("incorrect"),"0".repeat(64),10000,budget())).code);
        var config = sample("gradle.properties");
        assertEquals("CACHE-001",assertThrows(BuildStop.class,() -> VerifiedCache.unpackSeed(config,home,budget())).code);
        assertFalse(Files.exists(home.resolve("gradle.properties")));
    }
}
