package org.bedrock2java.e01.adapter;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.fabric.FabricProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Conservative release-review alarm, NOT a runtime attestation source or positive build check.
 * These identities were taken independently from the D132 source revision (4d8430cf).
 * Even a comment-only change can trigger review. Do not just replace the expected digest:
 * review the effective recipe, and retire/requalify the control whenever that recipe changes.
 */
class D132SourceGuardTest {
    private static final String RECHECK = "D132 identity changed: review the effective recipe before relying on it.";
    private static final String PKG = "java/org/bedrock2java/e01/adapter/";
    private static final Path SOURCE = Vectors.ROOT.resolve("build-adapter/src");
    @TempDir Path temp;

    @Test void qualificationIsNotSilentlyCarriedOntoDifferentPreparationOrControlCode() throws Exception {
        var parts = new TreeMap<String, String>();
        for (String name : List.of("ArtifactCatalog", "ArtifactStore", "Budget", "CapsuleProcess", "IsolatedLoom",
                "LinuxCapsule", "LinuxLibraries", "OfficialTransport", "OriginalLayout", "PlatformTls",
                "PrivatePaths", "VerifiedCache")) {
            parts.put(name, sha(javaSource(SOURCE.resolve("main/" + PKG + name + ".java")).getBytes(StandardCharsets.UTF_8)));
        }
        String evidence = javaSource(SOURCE.resolve("test/" + PKG + "SectionEvidence.java"));
        int first = evidence.indexOf("    private static boolean control(");
        int after = evidence.indexOf("    private static boolean plans(", first);
        assertTrue(first >= 0 && after > first, RECHECK);
        parts.put("fixed-control+writeControl", sha(evidence.substring(first, after).getBytes(StandardCharsets.UTF_8)));
        parts.put("wrapper.properties", sha(Files.readAllBytes(Vectors.ROOT.resolve("gradle/wrapper/gradle-wrapper.properties"))));
        var manifest = new StringBuilder();
        parts.forEach((key, hash) -> manifest.append(key).append(' ').append(hash).append('\n'));
        assertEquals("5fbb99ac345418a96cb6be75553de7faa8dca81463fa915c6f65856ab894672e",
                sha(manifest.toString().getBytes(StandardCharsets.US_ASCII)), RECHECK);
    }

    @Test void productBuildInputsStillMatchTheReviewedEditableTemplate() throws Exception {
        Path project = temp.resolve("editable");
        FabricProject.emit(Vectors.plan("lima"), project);
        var files = Map.of(
                "settings.gradle", "2f0f9cdcc1cb96859793515ac6d5e9a98006c3b9275a01614893f3fb14c30d29",
                "build.gradle", "da58799f3fcd63f1194232ef223af1aaaab76985846e793cef889fb9cb0c90ae",
                "gradle.properties", "4cac1f7dce5ed98107117d6ec218ff63e14177b9128eae9d048ade8877c9f77e",
                "gradle/wrapper/gradle-wrapper.properties", "62779c1edca4389b50577428c5cab724a2ddd3ea4cac0685ce48bab709cce6c6",
                "gradle/wrapper/gradle-wrapper.jar", "3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98",
                "gradlew", "a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
                "gradlew.bat", "f17917f8dbe61182b149273ee78090fec1197442c3f38276af907bfa5190db16");
        for (var entry : files.entrySet()) {
            assertEquals(entry.getValue(), sha(Files.readAllBytes(project.resolve(entry.getKey()))),
                    entry.getKey() + ": " + RECHECK);
        }
    }

    private static String javaSource(Path path) throws Exception {
        // Java normalizes line terminators; binary tools and emitted files above are checked byte for byte.
        return Files.readString(path).replace("\r\n", "\n").replace('\r', '\n');
    }

    private static String sha(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
