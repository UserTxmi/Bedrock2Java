package org.bedrock2java.e01.adapter;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Trusted installation data, not loaded from a plan, working directory, home or writable cache. */
final class ArtifactCatalog {
    static final long MAX_OBJECT = 256L << 20, MAX_TOTAL = 2L << 30;
    private static final Set<String> R2_CENTRAL_FILES = Set.of(
            "com/google/errorprone/error_prone_annotations/2.48.0/error_prone_annotations-2.48.0.jar",
            "com/google/errorprone/error_prone_annotations/2.48.0/error_prone_annotations-2.48.0.pom",
            "com/google/errorprone/error_prone_parent/2.48.0/error_prone_parent-2.48.0.pom",
            "com/google/guava/guava-parent/28.0-jre/guava-parent-28.0-jre.pom",
            "com/google/guava/guava/28.0-jre/guava-28.0-jre.jar",
            "com/google/guava/guava/28.0-jre/guava-28.0-jre.pom",
            "io/netty/netty-parent/4.2.16.Final/netty-parent-4.2.16.Final.pom",
            "io/netty/netty-transport-native-epoll/4.2.16.Final/netty-transport-native-epoll-4.2.16.Final.pom",
            "io/netty/netty-transport-native-kqueue/4.2.16.Final/netty-transport-native-kqueue-4.2.16.Final.pom",
            "org/bouncycastle/bc-jdk18on-bom/1.84/bc-jdk18on-bom-1.84.pom",
            "org/cadixdev/at/0.1.0-rc1/at-0.1.0-rc1.jar",
            "org/cadixdev/at/0.1.0-rc1/at-0.1.0-rc1.pom",
            "org/cadixdev/bombe/0.3.4/bombe-0.3.4.jar",
            "org/cadixdev/bombe/0.3.4/bombe-0.3.4.pom",
            "org/cadixdev/lorenz/0.5.7/lorenz-0.5.7.jar",
            "org/cadixdev/lorenz/0.5.7/lorenz-0.5.7.module",
            "org/cadixdev/lorenz/0.5.7/lorenz-0.5.7.pom",
            "org/jetbrains/annotations/26.0.2/annotations-26.0.2.jar",
            "org/jetbrains/annotations/26.0.2/annotations-26.0.2.module",
            "org/jetbrains/annotations/26.0.2/annotations-26.0.2.pom",
            "org/ow2/ow2/1.5.1/ow2-1.5.1.pom",
            "org/ow2/ow2/1.5/ow2-1.5.pom",
            "org/sonatype/oss/oss-parent/9/oss-parent-9.pom");

    record Pin(String id, long bytes, String sha256, URI origin) {
        Pin {
            if (!id.matches("[a-z][a-z0-9-]{0,63}") || bytes <= 0 || bytes > MAX_OBJECT
                    || !sha256.matches("[0-9a-f]{64}") || !allowed(origin))
                throw new IllegalArgumentException("Invalid E01 artifact pin");
        }
        private static boolean allowed(URI u) {
            if (!"https".equals(u.getScheme()) || u.getHost() == null || u.getPort() != -1
                    || u.getUserInfo() != null || u.getQuery() != null || u.getFragment() != null
                    || !u.normalize().equals(u) || !u.getRawPath().matches("/[a-zA-Z0-9+._/-]+"))
                return false;
            return switch (u.getHost()) {
                case "github.com" -> u.getPath().equals("/gradle/gradle-distributions/releases/download/"
                        + "v9.8.2/gradle-9.8.2-bin.zip");
                case "libraries.minecraft.net" -> true; // only exact release-owned paths in the lock
                case "maven.fabricmc.net" -> u.getPath().startsWith("/net/fabricmc/")
                        || u.getPath().matches("/io/github/llamalad7/mixinextras-fabric/0[.]5[.]5/mixinextras-fabric-0[.]5[.]5[.](jar|pom)");
                case "repo.maven.apache.org" -> u.getPath().startsWith("/maven2/com/google/code/gson/")
                        || u.getPath().startsWith("/maven2/org/ow2/asm/")
                        || u.getPath().startsWith("/maven2/org/jetbrains/kotlin/")
                        || u.getPath().startsWith("/maven2/") && R2_CENTRAL_FILES.contains(u.getPath().substring(8));
                case "piston-meta.mojang.com" -> u.getPath().matches("/v1/packages/[a-f0-9]{40}/26[.]3[.]json");
                case "piston-data.mojang.com" -> u.getPath().matches("/v1/objects/[a-f0-9]{40}/(client|server)[.]jar");
                default -> false;
            };
        }
    }

    private final List<Pin> pins;
    private final String fingerprint;

    ArtifactCatalog(List<Pin> entries) {
        if (entries.isEmpty() || entries.size() > 512) throw new IllegalArgumentException("Invalid catalog count");
        var sorted = new TreeMap<String,Pin>();
        long n = 0;
        for (var p : entries) {
            if (sorted.put(p.id(),p) != null || (n += p.bytes()) > MAX_TOTAL)
                throw new IllegalArgumentException("Invalid catalog");
        }
        pins = List.copyOf(sorted.values());
        var hash = VerifiedCache.digest();
        for (var p : pins) hash.update((p.id()+" "+p.bytes()+" "+p.sha256()+" "+p.origin()+"\n")
                .getBytes(StandardCharsets.US_ASCII));
        fingerprint = VerifiedCache.hex(hash.digest());
    }

    static ArtifactCatalog bundled() throws IOException {
        List<Pin> list = new ArrayList<>();
        for (String name:List.of("official-v1.lock","mojang-linux-v1.lock","official-direct-v1.lock","official-r2-v1.lock")) read(name,list);
        return new ArtifactCatalog(list);
    }
    private static void read(String name,List<Pin> list) throws IOException {
        try (var stream = ArtifactCatalog.class.getResourceAsStream(name)) {
            if (stream == null) throw new IOException("Installation catalog unavailable");
            byte[] bytes = stream.readNBytes(131073);
            if (bytes.length > 131072) throw new IOException("Installation catalog too large");
            for (String row : new String(bytes,StandardCharsets.US_ASCII).lines().toList()) {
                if (row.isBlank() || row.startsWith("#")) continue;
                String[] f = row.split(" ",-1);
                if (f.length != 4) throw new IOException("Invalid installation catalog");
                list.add(new Pin(f[0], Long.parseLong(f[1]), f[2], URI.create(f[3])));
            }
        } catch (IllegalArgumentException e) { throw new IOException("Invalid installation catalog"); }
    }
    List<Pin> pins() { return pins; }
    String fingerprint() { return fingerprint; }
}
