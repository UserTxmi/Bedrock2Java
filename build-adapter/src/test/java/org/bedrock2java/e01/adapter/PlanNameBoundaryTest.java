package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ServiceLoader;
import org.bedrock2java.e01.Ports.Backend;
import org.bedrock2java.e01.Ports.Failed;
import org.bedrock2java.e01.Ports.Item;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Ports.Workspace;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** No frontend, game, process or network: probe the real no-argument provider's typed boundary. */
class PlanNameBoundaryTest {
    @TempDir Path temp;

    @Test void formattingFailsBeforeWorkspaceToolsOrCache() throws Exception {
        Backend backend = ServiceLoader.load(Backend.class).findFirst().orElseThrow();
        Plan lima = Vectors.plan("lima");
        Path root = temp.resolve("absent-work"), cache = temp.resolve("absent-cache");
        for (String name : new String[] {"§cLima", "Li§lma", "Li§oma", "Lima§r"}) {
            var invalid = new Plan(lima.schema(), lima.pack(), lima.modId(),
                    new Item(lima.item().id(), name, lima.item().stack()), lima.origin(), lima.png(), lima.pngSha256());
            for (Workspace workspace : new Workspace[] {null, new Workspace(root, cache, false),
                    new Workspace(root, cache, true)}) {
                var failure = assertInstanceOf(Failed.class, backend.build(invalid, workspace));
                assertEquals("PLAN-001", failure.code());
                assertFalse(failure.generated());
                assertFalse(Files.exists(root));
                assertFalse(Files.exists(cache));
            }
        }
    }
}
