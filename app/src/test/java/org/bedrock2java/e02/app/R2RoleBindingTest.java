package org.bedrock2java.e02.app;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import static org.bedrock2java.inspect.GoldenTools.copy;
import static org.bedrock2java.inspect.Inspection.Bundle;
import static org.junit.jupiter.api.Assertions.*;

/** The same synthetic source/Report/JSON pair, with a complete or incomplete visible projection. */
@EnabledOnOs(OS.LINUX)
@ResourceLock(Resources.SYSTEM_ERR)
class R2RoleBindingTest {
    @TempDir Path root;

    @ParameterizedTest(name = "intact {0}") @EnumSource(R2RoleSamples.Vector.class)
    void intactInterchange(R2RoleSamples.Vector v) throws Exception {
        var sample = R2RoleSamples.make(v);
        command(sample, sample.intact(), v.success());
    }

    @Test void intactLocationBeforePathLikeDisplayName() throws Exception {
        var sample = R2RoleSamples.make(R2RoleSamples.Vector.F9);
        var gold = sample.intact();
        String name = R2RoleSamples.Vector.F9.value;
        String prefix = "Dependencia de " + name + " · ";
        var reordered = new StringBuilder();
        int changed = 0;
        for (String line : gold.log().lines().toList()) {
            if (line.startsWith(prefix)) {
                line = "Declaración en " + line.substring(prefix.length()) + " — declarada por " + name;
                changed++;
            }
            reordered.append(line).append('\n');
        }
        assertEquals(2, changed, "Both blue declarations put the actual address first");
        command(sample, R2RoleSamples.human(gold.report(), gold.json(), reordered.toString()), 0);
    }

    @ParameterizedTest(name = "pack name in header only {0}")
    @EnumSource(value = R2RoleSamples.Vector.class, names = {"NAME_SELECTOR", "NAME_VERSION"})
    void intactNameMayBeShownOnlyInThePackHeader(R2RoleSamples.Vector v) throws Exception {
        var sample = R2RoleSamples.make(v);
        var gold = sample.intact();
        String prefix = "Dependencia de " + v.value + v.separator;
        var rows = gold.log().lines().toList();
        assertEquals(2, rows.stream().filter(s -> s.startsWith(prefix)).count());
        String log = String.join("\n", rows.stream().map(s -> s.startsWith(prefix)
                ? "Declaración: " + s.substring(prefix.length()) : s).toList()) + "\n";
        command(sample, R2RoleSamples.human(gold.report(), gold.json(), log), 0);
    }

    @ParameterizedTest(name = "omitted role {0}") @EnumSource(R2RoleSamples.Vector.class)
    void missingRoleIsNotProvedByOtherFields(R2RoleSamples.Vector v) throws Exception {
        var sample = R2RoleSamples.make(v);
        var gold = sample.intact();
        String line = sample.focus();
        String change = "";
        if (v.field != R2RoleSamples.Field.NAME) {
            assertTrue(line.endsWith(sample.suffix()));
            change = line.substring(0, line.length() - sample.suffix().length()) + "\n";
        }
        // One line (candidate and issue stay) or one suffix; no alteration to structured input.
        String log = R2RoleSamples.once(gold.log(), line + "\n", change);
        var incomplete = R2RoleSamples.human(gold.report(), gold.json(), log);
        assertSame(gold.report(), incomplete.report());
        assertEquals(gold.json(), incomplete.json());
        assertNotEquals(gold.html(), incomplete.html());
        command(sample, incomplete, 1);
    }

    @Test void canonicallyEquivalentButDifferentRequirementDoesNotCount() throws Exception {
        var sample = R2RoleSamples.make(R2RoleSamples.Vector.REQUIREMENT_TEXT);
        var gold = sample.intact();
        String literal = R2RoleSamples.Vector.REQUIREMENT_TEXT.value;
        String equivalent = Normalizer.normalize(literal, Normalizer.Form.NFC);
        assertNotEquals(literal, equivalent);
        String log = R2RoleSamples.once(gold.log(), sample.focus(),
                R2RoleSamples.once(sample.focus(), literal, equivalent));
        command(sample, R2RoleSamples.human(gold.report(), gold.json(), log), 1);
    }

    private void command(R2RoleSamples.Sample fixture, Bundle answer, int exit) throws Exception {
        commandAt(root, fixture, answer, exit);
    }

    static void commandAt(Path root, R2RoleSamples.Sample fixture, Bundle answer, int exit) throws Exception {
        Path input = root.resolve("input"), output = root.resolve("result");
        copy(fixture.source(), input);
        Files.writeString(Files.createDirectory(root.resolve("previous")).resolve("keep"), "old result\n");
        var before = R1CommandProbe.snapshot(root);
        var reads = new AtomicInteger();
        var renders = new AtomicInteger();
        var result = R1CommandProbe.run(input, output, view -> {
            assertEquals(fixture.source(), view);
            reads.incrementAndGet(); return fixture.intact().report().inventory();
        }, inventory -> {
            assertEquals(fixture.intact().report().inventory(), inventory);
            renders.incrementAndGet(); return answer;
        });
        assertEquals(1, reads.get()); assertEquals(1, renders.get());
        var after = new TreeMap<>(R1CommandProbe.snapshot(root));
        if (result.exit() == 1) {
            assertTrue(result.message().startsWith("Bedrock2Java: CONTRACT-001."), result.message());
            assertFalse(Files.exists(output));
        } else {
            R1CommandProbe.exact(output, answer);
            after.keySet().removeIf(k -> k.equals("result") || k.startsWith("result/"));
        }
        assertEquals(before, after, "source and previous output preserved, no staging residue");
        assertEquals(exit, result.exit(), result.message());
    }
}
