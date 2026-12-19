package org.bedrock2java.e01.app;

import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.app.testing.*;
import java.util.*;
import java.nio.file.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ProductionApplicationTest {
    @TempDir Path root;
    @Test @EnabledOnOs(OS.LINUX) void validSyntheticReceiptPublishesAndExistingDestinationSurvives() throws Exception {
        var provider=ServiceLoader.load(Application.class).findFirst().orElseThrow();
        var input=Path.of(System.getProperty("e01.root"),"examples","lima"); var output=root.resolve("out");
        var args=List.of("convert","--input",input.toString(),"--output",output.toString(),"--offline");
        assertEquals(0,provider.run(args,new ControlAnalyzer(),new ControlBackend()));
        var index=Receipts.JSON.readTree(Files.readAllBytes(output.resolve("report.json")));
        assertEquals("SUCCESS",index.path("status").asText());
        assertEquals(3,index.path("evidence").size());
        assertEquals("COMPILED",index.path("evidence").get(2).asText());
        byte[] previous=Files.readAllBytes(output.resolve("report.json"));
        assertEquals(1,provider.run(args,(s,m)->fail("occupied"),(p,w)->fail("occupied")));
        assertArrayEquals(previous,Files.readAllBytes(output.resolve("report.json")));
    }
    @Test void noProductionDoubleIsDiscoverable() {
        assertEquals(1,ServiceLoader.load(Application.class).stream().count());
        assertEquals(0,ServiceLoader.load(Analyzer.class).stream().count());
        assertEquals(0,ServiceLoader.load(Backend.class).stream().count());
    }
}
