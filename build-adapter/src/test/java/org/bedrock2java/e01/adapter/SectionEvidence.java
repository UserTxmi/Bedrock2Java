package org.bedrock2java.e01.adapter;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.jar.JarFile;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;

/** Explicit live entry points. Nonzero when an attempted real build is blocked; not a unit-test double. */
public final class SectionEvidence {
    private SectionEvidence() {}
    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("e01-section-c-", PrivatePaths.PRIVATE);
        boolean pass;
        try {
            String external = System.getenv("E01_VERIFIED_CACHE");
            Path cache = external == null ? Files.createDirectory(tmp.resolve("cache"),PrivatePaths.PRIVATE)
                    : Path.of(external);
            pass = switch (args[0]) { case "control" -> control(tmp,cache); case "plans" -> plans(tmp,cache);
                case "jdk" -> { VerifiedCache.jdk(new Budget(Duration.ofSeconds(60)));
                    System.out.println("PASS Linux x64 JDK tree " + VerifiedCache.JDK_TREE); yield true; }
                default -> throw new IllegalArgumentException("Unknown evidence series"); };
        } finally { PrivatePaths.removeOwnTemporary(tmp); }
        if (!pass) System.exit(2);
    }

    private static boolean control(Path tmp, Path cache) throws Exception {
        Path project = Files.createDirectory(tmp.resolve("control"),PrivatePaths.PRIVATE);
        Path out = Files.createDirectory(tmp.resolve("work"),PrivatePaths.PRIVATE);
        var ws = new Workspace(out,cache,false); PrivatePaths.validate(ws);
        writeControl(project);
        Path run = Files.createDirectory(tmp.resolve("attempt"),PrivatePaths.PRIVATE);
        Instant start = Instant.now();
        try {
            Path jar = IsolatedLoom.build(project,"b2j_control",ws,run,new Budget(Duration.ofSeconds(900)));
            try (var j = new JarFile(jar.toFile(),false)) {
                if (j.getEntry("org/bedrock2java/control/Control.class")==null || j.getEntry("fabric.mod.json")==null)
                    throw BuildStop.build();
            }
            System.out.printf("control %s..%s PASS JAR bytes=%d SHA256=%s%n",start,Instant.now(),Files.size(jar),
                    VerifiedCache.hex(VerifiedCache.digest().digest(Files.readAllBytes(jar))));
            return true;
        } catch (BuildStop e) {
            System.out.printf("control %s..%s %s %s (no verified JAR)%n", start,Instant.now(),
                    e.code.equals("HOST-001") || e.code.equals("CACHE-001") ? "BLOCKED" : "FAIL",e.code);
            return false;
        }
    }
    private static void writeControl(Path p) throws Exception {
        // Reviewed independent CC0 example structure, no C1, vectors, game binaries or user build files.
        Files.writeString(p.resolve("settings.gradle"), """
                pluginManagement {
                    repositories { maven { url = 'https://maven.fabricmc.net/' }; mavenCentral(); gradlePluginPortal() }
                }
                rootProject.name = 'b2j_control'
                """);
        Files.writeString(p.resolve("build.gradle"), """
                plugins { id 'net.fabricmc.fabric-loom' version '1.19.6' }
                version = '0.1.0'
                group = 'org.bedrock2java.control'
                dependencies {
                    minecraft 'com.mojang:minecraft:26.3'
                    implementation 'net.fabricmc:fabric-loader:0.20.1'
                    implementation 'net.fabricmc.fabric-api:fabric-api:0.169.0+26.3'
                }
                tasks.withType(JavaCompile).configureEach { options.release = 25 }
                """);
        Path source = p.resolve("src/main/java/org/bedrock2java/control");
        Files.createDirectories(source);
        Files.writeString(source.resolve("Control.java"), """
                package org.bedrock2java.control;
                public final class Control implements net.fabricmc.api.ModInitializer {
                    public void onInitialize() { }
                }
                """);
        Path resources = Files.createDirectories(p.resolve("src/main/resources"));
        Files.writeString(resources.resolve("fabric.mod.json"), """
                {"schemaVersion":1,"id":"b2j_control","version":"0.1.0","entrypoints":{
                 "main":["org.bedrock2java.control.Control"]},"depends":{"minecraft":"26.3",
                 "java":">=25","fabricloader":"0.20.1","fabric-api":"0.169.0+26.3"}}
                """);
        Path wrapper = Files.createDirectories(p.resolve("gradle/wrapper"));
        Path original = Vectors.ROOT.resolve("gradle/wrapper");
        VerifiedCache.verifiedCopy(original.resolve("gradle-wrapper.jar"),wrapper.resolve("gradle-wrapper.jar"),
                "3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98",1<<20,new Budget(Duration.ofSeconds(5)));
        Files.copy(original.resolve("gradle-wrapper.properties"),wrapper.resolve("gradle-wrapper.properties"));
    }
    private static boolean plans(Path tmp, Path cache) throws Exception {
        var backend = ServiceLoader.load(Backend.class).findFirst().orElseThrow();
        var subjects = new LinkedHashMap<String,Plan>();
        for (String kind : List.of("ruby","azure","lima")) subjects.put(kind,Vectors.plan(kind));
        for (var v : Map.of("ruby",5,"lima",3).entrySet()) {
            var p = subjects.get(v.getKey());
            subjects.put(v.getKey()+v.getValue(),new Plan(p.schema(),p.pack(),p.modId(),
                    new Item(p.item().id(),p.item().name(),v.getValue()),p.origin(),p.png(),p.pngSha256()));
        }
        boolean all = true;
        for (var e : subjects.entrySet()) {
            Path out = Files.createDirectory(tmp.resolve(e.getKey()),PrivatePaths.PRIVATE);
            var before = Instant.now();
            Result result = backend.build(e.getValue(),new Workspace(out,cache,false));
            if (result instanceof Failed f) {
                boolean produced = Files.isDirectory(out.resolve("project/src/main/java"))
                        && !Files.exists(out.resolve("mod"));
                System.out.printf("%s %s..%s %s %s generated=%s projectOnly=%s%n", e.getKey(),before,Instant.now(),
                        Set.of("HOST-001","CACHE-001").contains(f.code()) ? "BLOCKED" : "FAIL",
                        f.code(),f.generated(),produced);
                all = false;
            } else if (result instanceof Built b) {
                System.out.printf("%s %s..%s PASS inspected %s=%s files=%d%n",e.getKey(),before,Instant.now(),
                        b.jar(),b.hashes().get(b.jar()),b.hashes().size());
            }
        }
        return all;
    }
}
