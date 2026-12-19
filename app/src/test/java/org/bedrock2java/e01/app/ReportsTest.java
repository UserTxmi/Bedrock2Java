package org.bedrock2java.e01.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;
import static org.bedrock2java.e01.Ports.*;
import static org.junit.jupiter.api.Assertions.*;

class ReportsTest {
    @TempDir Path root;
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String JAR = "mod/b2j_" + "a".repeat(32) + "-0.1.0.jar";
    private static final String HASH = "8".repeat(64);
    private static final String GLINT = "/minecraft:item/components/minecraft:glint";
    private static final List<String> NAMES = List.of("report.json", "report.html", "conversion.log");
    private static final List<Evidence> COMPILE = List.of(Evidence.ANALYZED, Evidence.GENERATED, Evidence.COMPILED);

    private static Finding loss() {
        return new Finding("LOSS-001", Severity.WARNING, "ejemplo:lima", "BP/items/lima.json", GLINT,
            Fidelity.PARTIAL, "A < B & C", "Brillo ausente.", "Omitir brillo.", "Revisar a mano.");
    }
    private static RunReport partial() {
        return new RunReport("PARTIAL", Mode.PERMISSIVE, COMPILE, List.of(loss()), Map.of("java","25"),
            Map.of(JAR,HASH,"project/README.md",HASH), JAR, "", true);
    }
    private String read(String name) throws IOException { return Files.readString(root.resolve(name)); }
    private JsonNode model() throws IOException { return JSON.readTree(read("report.json")); }
    private String all() throws IOException {
        return read("report.json") + read("report.html") + read("conversion.log");
    }

    @Test void rendersStaticLossWithAllMachineFieldsAndMatchingTraces() throws Exception {
        Reports.write(root, partial());
        JsonNode m = model(), f = m.path("findings").get(0);
        assertEquals(1, m.path("schema").asInt()); assertEquals("PARTIAL", m.path("status").asText());
        assertEquals("PERMISSIVE", m.path("mode").asText()); assertEquals(JAR,m.path("jar").asText());
        assertEquals(3, m.path("evidence").size()); assertEquals("COMPILED", m.path("evidence").get(2).asText());
        assertEquals("25",m.path("versions").path("java").asText()); assertEquals(HASH,m.path("hashes").path(JAR).asText());
        var keys=new HashSet<String>(); f.fieldNames().forEachRemaining(keys::add);
        assertEquals(Set.of("code","severity","item","source","property","fidelity","cause","impact","action","remedy"),
                keys); assertEquals("A < B & C",f.path("cause").asText());
        String page=read("report.html"), log=read("conversion.log");
        var factory=DocumentBuilderFactory.newDefaultInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        Document doc=factory.newDocumentBuilder().parse(new InputSource(new StringReader(page.replace("<!doctype html>",""))));
        assertEquals("es",doc.getDocumentElement().getAttribute("lang"));
        var tags=doc.getElementsByTagName("*");
        var allowed=Set.of("html","head","title","meta","body","h1","h2","h3","p","section");
        for (int i=0;i<tags.getLength();i++) assertTrue(allowed.contains(tags.item(i).getNodeName()));
        assertTrue(page.contains("A &lt; B &amp; C")); assertTrue(doc.getDocumentElement().getTextContent().contains("A < B & C"));
        for (String s : List.of("LOSS-001","ejemplo:lima","BP/items/lima.json",GLINT,"WARNING","PARTIAL",
                "Brillo ausente.","Omitir brillo.","Revisar a mano.","Pérdida", JAR,HASH,"--offline","licencias")) {
            assertTrue(page.contains(s),s); assertTrue(log.contains(s),s);
        }
        assertFalse(page.contains("http://"));assertFalse(page.contains("https://"));
    }

    @Test void rejectedMissingAndLateFailureNeverClaimCompilation() throws Exception {
        var f=new Finding("TEXTURE-001",Severity.ERROR,"ejemplo:missing","RP/textures/items/missing.png",
                "minecraft:icon",Fidelity.INVALID,"Falta el PNG.","Sin icono.","Detener.","Restaurar PNG.");
        Reports.write(root,new RunReport("REJECTED",Mode.STRICT,List.of(Evidence.ANALYZED),List.of(f),
                Map.of(),Map.of(),null,"TEXTURE-001"));
        assertTrue(model().path("jar").isNull());assertEquals("RP/textures/items/missing.png",
                model().path("findings").get(0).path("source").asText());assertFalse(all().contains("COMPILED"));
        assertTrue(read("report.html").contains("Restaurá el PNG")); assertTrue(read("conversion.log").contains("Restaurá el PNG"));
        Path after=Files.createDirectory(root.resolve("late"));
        Reports.write(after,new RunReport("FAILED",Mode.PERMISSIVE,List.of(Evidence.ANALYZED,Evidence.GENERATED),
                List.of(),Map.of(),Map.of(),null,"BUILD-001"));
        for (String n:NAMES) {
            String v=Files.readString(after.resolve(n)); assertTrue(v.contains("BUILD-001"));
            assertTrue(v.contains("GENERATED"));assertFalse(v.contains("COMPILED"));assertFalse(v.contains("--offline"));
        }
    }

    @Test void protectsPrivacyInEveryProjectionAndNeverPromotesRuntimeEvidence() throws Exception {
        String marker = "private-marker-37";
        Finding f=new Finding("ITEM-001",Severity.ERROR,"/home/"+marker,"C:\\Users\\"+marker,
                "/secret/"+marker,Fidelity.INVALID,"dato /tmp/"+marker,"Bearer "+marker,
                "antes\n"+marker,"clave token="+marker);
        Reports.write(root,new RunReport("FAILED",Mode.STRICT,List.of(Evidence.ANALYZED,
                Evidence.RUNTIME_TESTED,Evidence.MANUALLY_VERIFIED),List.of(f),Map.of(),Map.of(),null,"ITEM-001"));
        assertFalse(all().contains(marker));assertFalse(all().contains("RUNTIME_TESTED"));
        assertFalse(all().contains("MANUALLY_VERIFIED"));assertTrue(all().contains(ReportPrivacy.OMITTED));
    }

    @Test void redactLabelledPathsAndExplicitCredentialMarkersInValidStructuredFields() throws Exception {
        String sample="ghp_inert_marker", harmless="token_bucket";
        var sensitive=new Finding("ITEM-001",Severity.ERROR,"demo:"+sample,"RP/textures/items/"+sample+".png",
                "/minecraft:item/components/"+sample,Fidelity.INVALID,"indicio42:/zona/control",
                "Sin recurso.","Detener.","Revisar.");
        var ordinary=new Finding("ITEM-001",Severity.ERROR,"demo:"+harmless,"BP/items/"+harmless+".json",
                "/minecraft:item/components/minecraft:icon",Fidelity.INVALID,"Entrada normal.","Sin icono.","Detener.","Revisar.");
        Reports.write(root,new RunReport("REJECTED",Mode.STRICT,List.of(Evidence.ANALYZED),
                List.of(sensitive,ordinary),Map.of(),Map.of(),null,"ITEM-001"));
        for(String n:NAMES) {
            var out=read(n);assertFalse(out.contains(sample));assertFalse(out.contains("zona/control"));
            assertTrue(out.contains("demo:token_bucket"));assertTrue(out.contains("BP/items/token_bucket.json"));
        }
        var first=model().path("findings").get(0);
        for(String key:List.of("item","source","property","cause")) assertEquals(ReportPrivacy.OMITTED,first.path(key).asText());
    }

    @Test void healthySuccessIsDeterministicAndRefusesAnOccupiedReport() throws Exception {
        RunReport ok=new RunReport("SUCCESS",Mode.STRICT,COMPILE,List.of(),Map.of("java","25"),
                Map.of("project/README.md",HASH,JAR,HASH),JAR,"",false);
        Path other=Files.createDirectory(root.resolve("other"));
        Reports.write(root,ok);Reports.write(other,ok);
        for (String n:NAMES) assertArrayEquals(Files.readAllBytes(root.resolve(n)),Files.readAllBytes(other.resolve(n)));
        assertThrows(FileAlreadyExistsException.class,()->Reports.write(root,ok));
        assertEquals("SUCCESS",model().path("status").asText());
        Path occupied=Files.createDirectory(root.resolve("occupied"));
        Files.writeString(occupied.resolve("report.json"),"preservado");
        assertThrows(FileAlreadyExistsException.class,()->Reports.write(occupied,ok));
        assertEquals("preservado",Files.readString(occupied.resolve("report.json")));
        assertFalse(Files.exists(occupied.resolve("report.html")));
    }
}
