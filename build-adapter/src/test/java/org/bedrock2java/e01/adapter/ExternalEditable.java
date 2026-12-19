package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports.Workspace;
import org.bedrock2java.e01.inspection.ProductionJarInspector;

/**
 * Operator-only entry point from a trusted checkout, never on the converter's production classpath.
 * Rebuilds an explicitly selected, owner-reviewed E01 editable copy; never discovers arbitrary Gradle scripts.
 * A previously generated project, not a plan, is the sole source of Java and assets.
 */
public final class ExternalEditable {
    private static final Map<String,String> SCAFFOLD = Map.of(
            "settings.gradle","2f0f9cdcc1cb96859793515ac6d5e9a98006c3b9275a01614893f3fb14c30d29",
            "build.gradle","da58799f3fcd63f1194232ef223af1aaaab76985846e793cef889fb9cb0c90ae",
            "gradlew","a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
            "gradlew.bat","f17917f8dbe61182b149273ee78090fec1197442c3f38276af907bfa5190db16",
            "gradle/wrapper/gradle-wrapper.jar","3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98",
            "gradle/wrapper/gradle-wrapper.properties","62779c1edca4389b50577428c5cab724a2ddd3ea4cac0685ce48bab709cce6c6");
    private static final Pattern ICON=Pattern.compile(
            "src/main/resources/assets/([a-z][a-z0-9_]{0,47})/textures/item/([a-z][a-z0-9_]{0,47})[.]png");
    record Surface(String mod, String javaFile, Map<String,String> manifest) {}
    private ExternalEditable() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !Set.of("prepare","rebuild").contains(args[0])) throw new IllegalArgumentException();
        run(path("E01_EDITABLE"),path("E01_REBUILD_OUT"),path("E01_VERIFIED_CACHE"),args[0].equals("rebuild"));
    }
    static Path path(String name) {
        String value=System.getenv(name);
        if (value==null || value.isBlank()) throw new IllegalArgumentException("Missing "+name);
        return Path.of(value);
    }
    static void disjoint(Path a,Path b) throws IOException {
        if(a.startsWith(b) || b.startsWith(a)) throw new IOException("Expected disjoint private roots");
    }
    private static void exclusive(Path source) throws IOException {
        if(!source.isAbsolute() || !source.equals(source.toRealPath()) ||
                !Files.getOwner(source).equals(Files.getOwner(Path.of("/proc/self"))) ||
                !Files.getPosixFilePermissions(source).equals(PosixFilePermissions.fromString("rwx------")))
            throw new IOException("Expected an owner-only, canonical external project");
    }

    static Surface inspect(Path source) throws IOException {
        exclusive(source);
        var hashes=ProductionJarInspector.inventory(source);
        if(hashes.size()!=14 || !hashes.entrySet().containsAll(SCAFFOLD.entrySet())) throw invalid();
        var lines=Files.readAllLines(source.resolve("gradle.properties"));
        if(lines.size()!=4 || !lines.getFirst().matches("archives_base_name=b2j_[0-9a-f]{32}")) throw invalid();
        String mod=lines.getFirst().substring("archives_base_name=".length());
        String props="archives_base_name="+mod+"\norg.gradle.daemon=false\norg.gradle.jvmargs=-Xmx1G\n"
                +"org.gradle.java.installations.auto-download=false\n";
        if(!props.equals(Files.readString(source.resolve("gradle.properties")))) throw invalid();
        var icons=hashes.keySet().stream().filter(p->ICON.matcher(p).matches()).toList();
        if(icons.size()!=1) throw invalid();
        var match=ICON.matcher(icons.getFirst()); if(!match.matches()) throw invalid();
        String prefix="src/main/resources/assets/"+match.group(1)+"/", stem=match.group(2);
        String javaFile="src/main/java/org/bedrock2java/generated/"+mod+"/ConvertedMod.java";
        var expected=new HashSet<>(SCAFFOLD.keySet());
        expected.addAll(List.of("README.md","gradle.properties","src/main/resources/fabric.mod.json",javaFile,
                prefix+"items/"+stem+".json",prefix+"models/item/"+stem+".json",
                prefix+"lang/en_us.json",icons.getFirst()));
        if(!expected.equals(hashes.keySet())) throw invalid();
        return new Surface(mod,javaFile,hashes);
    }
    private static IOException invalid() {return new IOException("Unsupported or changed E01 executable scaffold/inventory");}

    static Path run(Path project,Path out,Path cache,boolean live) throws Exception {
        var budget=new Budget(Duration.ofSeconds(900));
        var ws=new Workspace(out,cache,true); // no connected mode for the operator tool
        PrivatePaths.validate(ws);
        var original=inspect(project);
        disjoint(project,out); disjoint(project,cache);
        Path scratch=Files.createTempDirectory(out,".operator-",PrivatePaths.PRIVATE);
        try {
            Path clean=scratch.resolve("clean");
            PrivatePaths.copyProject(project,clean,budget);
            if(!original.equals(inspect(clean))) throw invalid();
            if(!live) {
                var inputs=IsolatedLoom.prepare(ws,scratch,budget);
                Path stage=IsolatedLoom.stage(clean,inputs.catalog(),scratch,budget);
                if(!original.equals(inspect(project)) || Files.mismatch(clean.resolve("build.gradle"),
                        stage.resolve("build.gradle"))==-1) throw invalid();
                budget.check();
                System.out.printf("%s PREPARED DATA ONLY project=%s files=%d originals=%s catalog=%s; no Loom or JAR%n",
                        Instant.now(),original.mod(),original.manifest().size(),inputs.originals().manifest(),
                        inputs.catalog().fingerprint());
                return null;
            }
            // Same qualified recipe, probe, JDK check, repository, fresh Gradle home, deadline and network-free capsule.
            // Only the positively checked scratch copy can reach it. No production API accepts an editable path.
            Path jar=IsolatedLoom.build(clean,original.mod(),ws,scratch,budget);
            if(!original.equals(inspect(project)) || !original.equals(inspect(clean))) throw invalid();
            String sha=sha(jar);
            Path privateJar=scratch.resolve("complete.jar");
            VerifiedCache.verifiedCopy(jar,privateJar,sha,4L<<20,budget); budget.check();
            Path result=out.resolve(original.mod()+"-0.1.0.jar");
            Files.createLink(result,privateJar); // same filesystem, no replacement, no partial publication
            System.out.printf("%s REBUILT archive=%s bytes=%d SHA-256=%s (not a Backend receipt)%n",
                    Instant.now(),result.getFileName(),Files.size(result),sha);
            return result;
        } finally {PrivatePaths.removeOwnTemporary(scratch);}
    }
    static String sha(Path jar) throws IOException {
        if(!VerifiedCache.regular(jar) || Files.size(jar)>4L<<20) throw invalid();
        return VerifiedCache.hex(VerifiedCache.digest().digest(Files.readAllBytes(jar)));
    }
}
