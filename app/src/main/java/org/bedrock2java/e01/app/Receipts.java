package org.bedrock2java.e01.app;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.security.*;
import java.util.*;
import static org.bedrock2java.e01.Ports.*;

/** Independently check the backend's claims against a bounded, descriptor-pinned capture.
 * The backend must have reaped its processes before returning. We never open receipt-supplied paths. */
final class Receipts {
    private Receipts() {}
    static final Map<String,String> VERSIONS = Map.of("minecraft","26.3","java","25","gradle","9.8.2",
            "loom","1.19.6","loader","0.20.1","fabricApi","0.169.0+26.3");
    static final String WRAPPER="3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98";
    private static final Map<String,String> WRAPPERS = Map.of(
        "project/gradlew","a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
        "project/gradlew.bat","f17917f8dbe61182b149273ee78090fec1197442c3f38276af907bfa5190db16",
        "project/gradle/wrapper/gradle-wrapper.jar",WRAPPER);
    static final JsonMapper JSON = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    static IOException invalid() { return new Boundaries.Failure("JAR-001"); }
    static void need(boolean value) throws IOException { if (!value) throw invalid(); }
    static String digest(byte[] bytes) { try {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); } }

    static void verify(Plan plan, Built built, Workspace workspace, Boundaries.Session session)
            throws IOException, InterruptedException {
        String jar = "mod/" + plan.modId() + "-0.1.0.jar";
        need(jar.equals(built.jar()) && built.elapsedMillis() >= 0 &&
                built.versions().entrySet().containsAll(VERSIONS.entrySet()) && built.versions().size() <= 32);
        Map<String,byte[]> files = session.verifiedOutputs();
        need(files.keySet().equals(built.hashes().keySet()) && files.containsKey(jar));
        for (var e: files.entrySet()) {
            need(ReportPrivacy.artifact(e.getKey()) && digest(e.getValue()).equals(built.hashes().get(e.getKey())));
        }
        for (var wrapper: WRAPPERS.entrySet()) need(wrapper.getValue().equals(built.hashes().get(wrapper.getKey())));
        var structure = new ProjectLayout(plan);
        try {
            structure.check(files, jar);
            ArchiveReceipt.check(files.get(jar), files, plan, structure, workspace.root().getParent());
        } catch (RuntimeException | IOException malformed) {
            if (malformed instanceof java.io.InterruptedIOException interrupted) throw interrupted;
            if (malformed instanceof Boundaries.Failure classified) throw classified;
            throw invalid();
        }
    }

    /** Use the JDK .properties decoder, but never silently accept its last-value-wins behavior. */
    private static Properties uniqueProperties(byte[] bytes) throws IOException {
        need(bytes != null);
        if (bytes.length > 64 * 1024) throw new Boundaries.Failure("LIMIT-001");
        var values = new Properties() {
            @Override public synchronized Object put(Object key, Object value) {
                if (containsKey(key)) throw new IllegalArgumentException("Duplicate property");
                return super.put(key,value);
            }
        };
        values.load(new ByteArrayInputStream(bytes));
        return values;
    }

    /** Both presence and exact decoded entries are mandatory for the editable build. */
    static void checkEditableProperties(String modId, byte[] bytes) throws IOException {
        var expected = Map.of("archives_base_name", modId, "org.gradle.daemon", "false",
                "org.gradle.jvmargs", "-Xmx1G", "org.gradle.java.installations.auto-download", "false");
        need(expected.equals(uniqueProperties(bytes)));
    }

    record ProjectLayout(String id, String namespace, String item, String resources) {
        ProjectLayout(Plan p) { this(p.modId(), p.item().id().split(":")[0], p.item().id().split(":")[1],
                                     "project/src/main/resources/"); }
        Set<String> assets() {
            String root="assets/"+namespace+"/";
            return Set.of("fabric.mod.json",root+"items/"+item+".json", root+"models/item/"+item+".json",
                    root+"textures/item/"+item+".png", root+"lang/en_us.json");
        }
        String icon() { return "assets/"+namespace+"/textures/item/"+item+".png"; }
        void check(Map<String,byte[]> files, String jar) throws IOException {
            Set<String> rootFiles = Set.of("project/build.gradle", "project/build.gradle.kts", "project/settings.gradle",
                "project/settings.gradle.kts","project/README.md","project/gradle.properties","project/gradlew","project/gradlew.bat",
                "project/gradle/wrapper/gradle-wrapper.jar","project/gradle/wrapper/gradle-wrapper.properties",
                "project/LICENSE","project/LICENSE.txt");
            var entries=files.keySet();
            need(entries.contains("project/README.md") && files.get("project/README.md").length>0 &&
                    (entries.contains("project/build.gradle") ^ entries.contains("project/build.gradle.kts")) &&
                    (entries.contains("project/settings.gradle") ^ entries.contains("project/settings.gradle.kts")));
            for (String s: assets()) need(entries.contains(resources+s));
            boolean source = false;
            for (String e: entries) {
                if (e.equals(jar) || rootFiles.contains(e)) continue;
                if (e.matches("project/src/main/java/(?:[A-Za-z_$][A-Za-z0-9_$]*/)*[A-Za-z_$][A-Za-z0-9_$]*[.]java")) {
                    need(files.get(e).length>0); source=true; continue;
                }
                need(e.startsWith(resources) && assets().contains(e.substring(resources.length())));
            }
            need(source);
            var props=uniqueProperties(files.get("project/gradle/wrapper/gradle-wrapper.properties"));
            Set<String> wrapperKeys=Set.of("distributionBase","distributionPath","distributionSha256Sum","distributionUrl",
                    "networkTimeout","retries","retryBackOffMs","validateDistributionUrl","zipStoreBase","zipStorePath");
            need(wrapperKeys.containsAll(props.stringPropertyNames()));
            for(String k:List.of("distributionBase","zipStoreBase"))
                need("GRADLE_USER_HOME".equals(props.getProperty(k,"GRADLE_USER_HOME")));
            for(String k:List.of("distributionPath","zipStorePath"))
                need("wrapper/dists".equals(props.getProperty(k,"wrapper/dists")));
            for(String k:List.of("networkTimeout","retries","retryBackOffMs"))
                need(props.getProperty(k,"0").matches("[0-9]{1,6}"));
            checkEditableProperties(id, files.get("project/gradle.properties"));
            need("https://services.gradle.org/distributions/gradle-9.8.2-bin.zip".equals(props.getProperty("distributionUrl")) &&
                "21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607".equals(props.getProperty("distributionSha256Sum")) &&
                "true".equals(props.getProperty("validateDistributionUrl","true")));
        }
    }
}
