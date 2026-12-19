package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.inspection.ProductionJarInspector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;

@EnabledOnOs(OS.LINUX)
class BackendSectionTest {
    @TempDir Path temp;
    private final Backend backend = ServiceLoader.load(Backend.class).findFirst().orElseThrow();

    @Test void validateBeforeAnyWorkspaceOrTools() throws Exception {
        var p=Vectors.plan("lima");
        var nullWorkspace = backend.build(new Plan(p.schema(),p.pack(),p.modId(),p.item(),p.origin(),p.png(),
                "0".repeat(64)),null);
        assertEquals("PLAN-001",assertInstanceOf(Failed.class,nullWorkspace).code());
    }
    @Test void goldenOfflineMissPreservesEditableProjectsButNoModOrReceipt() throws Exception {
        Path cache=Files.createDirectory(temp.resolve("cache"),PrivatePaths.PRIVATE);
        for (String id : List.of("ruby","azure","lima")) {
            Path root=Files.createDirectory(temp.resolve(id),PrivatePaths.PRIVATE);
            var p=Vectors.plan(id);
            var result=assertInstanceOf(Failed.class,backend.build(p,new Workspace(root,cache,true)));
            assertEquals("CACHE-001",result.code()); assertTrue(result.generated());
            assertEquals(14,ProductionJarInspector.inventory(root).size());
            assertFalse(Files.exists(root.resolve("mod")));
            try (var files=Files.list(cache)) { assertEquals(0,files.count()); }
        }
    }
    @Test void exactProjectWhitelistRejectsEqualCardinalitySubstitution() throws Exception {
        var plan=Vectors.plan("lima"); var exact=FabricBackend.expectedProject(plan);
        assertEquals(14,exact.size());
        var swapped=new HashSet<>(exact);
        assertTrue(swapped.remove("project/src/main/resources/assets/b2j_demo/textures/item/lima.png"));
        assertTrue(swapped.add("project/irrelevant.txt"));
        assertEquals(exact.size(),swapped.size());
        assertEquals("JAR-001",assertThrows(BuildStop.class,()->FabricBackend.requireProjectPaths(plan,swapped)).code);
        Path dest=Files.createDirectory(temp.resolve("other"),PrivatePaths.PRIVATE);
        org.bedrock2java.fabric.FabricProject.emit(plan,dest.resolve("project"));
        var actual=ProductionJarInspector.inventory(dest).keySet();
        assertEquals(exact,actual); assertDoesNotThrow(()->FabricBackend.requireProjectPaths(plan,actual));
    }
    @Test void neverReceiptForInvalidArchive() throws Exception {
        var p=Vectors.plan("lima");
        Path dest=Files.createDirectory(temp.resolve("root"),PrivatePaths.PRIVATE);
        Path jar=Files.writeString(temp.resolve(p.modId()+"-0.1.0.jar"),"not an archive");
        var stop=assertThrows(BuildStop.class,()->FabricBackend.receipt(p,dest,jar,Map.of(),
                System.nanoTime(),new Budget(Duration.ofSeconds(5))));
        assertEquals("JAR-001",stop.code); assertFalse(Files.exists(dest.resolve("mod")));
    }
}
