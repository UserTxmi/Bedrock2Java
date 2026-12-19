package org.bedrock2java.e01.adapter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.fabric.FabricProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** CA-01 and independent control/product policy. Does not run Gradle on an unverified project. */
class R2GradlePolicyTest {
    @TempDir Path temp;

    @Test void fourPropertiesWithoutDuplicatesExtrasOrEscapedValues() throws Exception {
        for (String name : new String[]{"ruby", "azure", "lima"}) {
            var p = Vectors.plan(name);
            var project = temp.resolve(name);
            FabricProject.emit(p, project);
            assertFour(project, p.modId());
        }
        var p = Vectors.plan("lima");
        var pack = UUID.fromString("561d5b48-5857-472f-9b61-cb44b4730664");
        var id = "b2j_" + pack.toString().replace("-", "");
        var independent = new Plan(1, pack, id, p.item(), p.origin(), p.png(), p.pngSha256());
        var project = temp.resolve("different-pack");
        FabricProject.emit(independent, project);
        assertFour(project, id);
    }

    @Test void independentControlAndEmitterUseTheSameLocalPluginRepository() throws Exception {
        var control = Files.createDirectory(temp.resolve("control"));
        SectionEvidence.writeControl(control);
        var product = temp.resolve("product");
        FabricProject.emit(Vectors.plan("lima"), product);
        String expected = """
                pluginManagement {
                    repositories {
                        maven {
                            name = 'E01VerifiedPlugins'
                            url = new File(settingsDir, '../repository').toURI()
                            metadataSources { gradleMetadata(); mavenPom() }
                        }
                    }
                }
                """;
        assertEquals(expected + "rootProject.name = 'b2j_control'\n", Files.readString(control.resolve("settings.gradle")));
        assertEquals(expected + "rootProject.name = 'converted-item'\n", Files.readString(product.resolve("settings.gradle")));
        assertFour(control, "b2j_control");
    }

    private static void assertFour(Path project, String expectedId) throws Exception {
        var lines = Files.readAllLines(project.resolve("gradle.properties"));
        assertEquals(4, lines.size());
        assertEquals(Set.of("archives_base_name=" + expectedId, "org.gradle.daemon=false",
                "org.gradle.jvmargs=-Xmx1G", "org.gradle.java.installations.auto-download=false"), new HashSet<>(lines));
    }
}
