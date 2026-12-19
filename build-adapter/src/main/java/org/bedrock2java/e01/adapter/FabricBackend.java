package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.inspection.ProductionJarInspector;
import org.bedrock2java.fabric.FabricProject;

/** E01/v1 no-argument trusted provider. Never resolves an Origin or accepts a project from an input pack. */
public final class FabricBackend implements Backend {
    static final Map<String,String> VERSIONS = Map.of("minecraft","26.3","java","25","gradle","9.8.2",
            "loom","1.19.6","loader","0.20.1","fabricApi","0.169.0+26.3");

    @Override public Result build(Plan plan, Workspace ws) throws IOException, InterruptedException {
        long start = System.nanoTime();
        var budget = new Budget(Duration.ofSeconds(900));
        // This operation is intentionally before platform, Workspace, cache, classpath resources and subprocess access.
        try { FabricProject.validate(plan); }
        catch (IllegalArgumentException e) {
            return new Failed("PLAN-001","Invalid e01/v1 plan.","Provide a valid typed plan with its original icon.",false);
        }
        boolean generated = false;
        try {
            budget.check();
            if (!"Linux".equals(System.getProperty("os.name"))) throw BuildStop.host();
            PrivatePaths.validate(ws);
            Path project = ws.root().resolve("project");
            FabricProject.emit(plan,project);
            generated = true;
            Map<String,String> original = ProductionJarInspector.inventory(ws.root());
            requireProjectPaths(plan,original.keySet());
            Path scratch = Files.createTempDirectory("b2j-e01-build-", PrivatePaths.PRIVATE);
            try {
                if (scratch.startsWith(ws.root()) || scratch.startsWith(ws.cache())) throw PrivatePaths.path();
                Path artifact = IsolatedLoom.build(project,plan.modId(),ws,scratch,budget);
                return receipt(plan,ws.root(),artifact,original,start,budget);
            } finally { PrivatePaths.removeOwnTemporary(scratch); }
        } catch (BuildStop e) {
            return new Failed(e.code,e.getMessage(),e.remedy,generated);
        } catch (IOException | UnsupportedOperationException e) {
            // No raw tool output, data, directory names, or environmental values cross the public port.
            throw new IOException("Private E01 workspace or tool I/O failed.");
        }
    }

    /** Compare C1's output with the frozen editable-project surface, not merely an entry count. */
    static Set<String> expectedProject(Plan plan) {
        String base = "project/", resources = base+"src/main/resources/";
        String[] id = plan.item().id().split(":",2);
        String assets = resources+"assets/"+id[0]+"/", item = id[1];
        return Set.of(base+"README.md",base+"gradlew",base+"gradlew.bat",base+"settings.gradle",base+"build.gradle",
                base+"gradle.properties",base+"gradle/wrapper/gradle-wrapper.jar",
                base+"gradle/wrapper/gradle-wrapper.properties",resources+"fabric.mod.json",
                base+"src/main/java/"+FabricProject.entrypoint(plan).replace('.','/')+".java",
                assets+"lang/en_us.json",assets+"items/"+item+".json",assets+"models/item/"+item+".json",
                assets+"textures/item/"+item+".png");
    }

    static void requireProjectPaths(Plan plan, Set<String> actual) throws BuildStop {
        if (!expectedProject(plan).equals(actual)) throw jarStop();
    }

    static Built receipt(Plan plan, Path root, Path artifact, Map<String,String> original, long start, Budget budget)
            throws IOException, InterruptedException {
        budget.check();
        try { ProductionJarInspector.inspect(artifact, plan); }
        catch (IOException e) { throw jarStop(); }
        requireProjectPaths(plan,original.keySet());
        String name = plan.modId() + "-0.1.0.jar", relative = "mod/" + name;
        Path dir = Files.createDirectory(root.resolve("mod"),PrivatePaths.PRIVATE);
        Path file = dir.resolve(name);
        boolean completed = false, owned = false;
        try {
            var digest = VerifiedCache.digest();
            try (var in = Files.newInputStream(artifact,LinkOption.NOFOLLOW_LINKS);
                 var out = Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)) {
                owned = true;
                VerifiedCache.copy(in,out,4L<<20,digest,budget);
            }
            // Inspect the exact private copy, then compare its complete inventory with the clean input generation.
            ProductionJarInspector.inspect(file,plan);
            var hashes = ProductionJarInspector.inventory(root);
            var expected = new TreeMap<>(original); expected.put(relative,VerifiedCache.hex(digest.digest()));
            if (!hashes.equals(expected)) throw jarStop();
            budget.check();
            var result = new Built(relative,hashes,VERSIONS,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));
            completed = true;
            return result;
        } catch (BuildStop e) { throw e; }
        catch (IOException e) { throw jarStop(); }
        finally {
            if (!completed) {
                if (owned) Files.deleteIfExists(file);
                Files.deleteIfExists(dir);
            }
        }
    }
    static BuildStop jarStop() { return new BuildStop("JAR-001","Production artifact or inventory did not match.",
            "Inspect the private pinned build output and regenerate the clean project."); }
}
