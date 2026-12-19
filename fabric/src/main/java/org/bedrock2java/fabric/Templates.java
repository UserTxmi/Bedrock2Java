package org.bedrock2java.fabric;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Static Gradle surface. Only a pack UUID-derived identifier is serialized to gradle.properties. */
final class Templates {
    private static final Map<String, String> LAUNCHER = Map.of(
            "gradlew", "a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
            "gradlew.bat", "f17917f8dbe61182b149273ee78090fec1197442c3f38276af907bfa5190db16",
            "gradle/wrapper/gradle-wrapper.jar", "3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98",
            "gradle/wrapper/gradle-wrapper.properties", "62779c1edca4389b50577428c5cab724a2ddd3ea4cac0685ce48bab709cce6c6");
    private static final String SETTINGS = """
            pluginManagement {
                repositories {
                    maven {
                        name = 'E01VerifiedPlugins'
                        url = new File(settingsDir, '../repository').toURI()
                        metadataSources { gradleMetadata(); mavenPom() }
                    }
                }
            }
            rootProject.name = 'converted-item'
            """;
    private static final String BUILD = """
            plugins { id 'net.fabricmc.fabric-loom' version '1.19.6' }
            version = '0.1.0'
            base { archivesName = providers.gradleProperty('archives_base_name').get() }
            dependencies {
                minecraft 'com.mojang:minecraft:26.3'
                implementation 'net.fabricmc:fabric-loader:0.20.1'
                implementation 'net.fabricmc.fabric-api:fabric-api:0.169.0+26.3'
            }
            java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
            tasks.withType(JavaCompile).configureEach { options.release = 25; options.encoding = 'UTF-8' }
            tasks.withType(AbstractArchiveTask).configureEach {
                preserveFileTimestamps = false
                reproducibleFileOrder = true
            }
            """;
    private static final String README = """
            # Editable Fabric item
            E01/v1 generated sources and resources only. Generation is not a successful compilation,
            runtime observation or gameplay test. Edit the common Java initializer and assets under src/main.
            Use a private compatible host, verified JDK 25 and dedicated trusted Gradle cache. Gradle 9.8.2,
            Loom 1.19.6, Minecraft Java 26.3, Loader 0.20.1 and Fabric API 0.169.0+26.3 are pinned.
            Plugin resolution is local-only: the pinned plugin and its metadata must be present in the
            verified read-only Maven repository mounted as ../repository next to the private project copy.
            The checkout does not supply a game cache. Prepare the wrapper distribution and verified inputs
            first. Only on an authorized host with a new private home, a real network-isolated build, and
            the reviewed Loom inputs and repository prepared, use ./gradlew --no-daemon --offline clean build
            (Windows wrapper: gradlew.bat; no Windows containment is claimed). --offline alone does not
            isolate the process. A successful Loom build writes its production JAR in build/libs.
            No game files are bundled. Nothing here installs the mod, launches the game or accepts a license.
            """;

    private Templates() {}

    static void addTo(Map<String, byte[]> files, String modId) throws IOException {
        for (var entry : LAUNCHER.entrySet()) {
            String path = entry.getKey();
            String name = path.substring(path.lastIndexOf('/') + 1);
            try (var in = Templates.class.getResourceAsStream("launcher/" + name)) {
                if (in == null) throw new IOException("Trusted launcher resource not provisioned");
                byte[] contents = in.readNBytes(128 * 1024 + 1);
                if (contents.length > 128 * 1024 || !PlanRules.sha256(contents).equals(entry.getValue())) {
                    throw new IOException("Trusted launcher checksum mismatch");
                }
                files.put(path, contents);
            }
        }
        files.put("settings.gradle", text(SETTINGS));
        files.put("build.gradle", text(BUILD));
        files.put("gradle.properties", text("archives_base_name=" + modId + "\norg.gradle.daemon=false\n"
                + "org.gradle.jvmargs=-Xmx1G\norg.gradle.java.installations.auto-download=false\n"));
        files.put("README.md", text(README));
    }

    private static byte[] text(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
