package org.bedrock2java.e02.app;

import static org.bedrock2java.inspect.GoldenTools.*;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

class InspectionBundleTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static Bundle text(Bundle b, String json, String html, String log) {
        return new Bundle(b.report(), json, html, log);
    }
    private static Bundle model(Bundle b, Report r) throws Exception {
        return new Bundle(r, JSON.writeValueAsString(r) + "\n", b.html(), b.log());
    }
    private static void rejects(Inventory inv, Bundle changed) {
        var fault = assertThrows(Fault.class, () -> BundleReceipt.verify(inv, changed, InspectTime.start()));
        assertEquals("CONTRACT-001", fault.code());
    }
    @Test void goldenAndAlternateLegalEncodingAccepted() throws Exception {
        for (boolean solo : List.of(false, true)) {
            var b = bundle(solo);
            var i = inventory(solo);
            assertEquals(b.log(), new String(BundleReceipt.verify(i, b, InspectTime.start()).log(), StandardCharsets.UTF_8));
            ObjectNode root = (ObjectNode) JSON.readTree(b.json());
            var status = root.remove("status");
            root.set("status", status);
            var json = JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root) + "\n";
            var original = "Inspección Bedrock";
            var human = "Resultado de la Inspección Bedrock";
            var html = b.html().replace("<pre>" + original, "<pre>" + human)
                    .replace("/dependencies/1", " · segunda dependencia");
            var alternate = text(b, json, html, b.log().replace(original, human)
                    .replace("/dependencies/1", " · segunda dependencia"));
            assertDoesNotThrow(() -> BundleReceipt.verify(i, alternate, InspectTime.start()));
        }
    }
    @Test void jsonRequiresAllFieldsExactlyOnceAndCorrectTypes() throws Exception {
        var b = bundle(false);
        var i = inventory(false);
        for (var json : List.of(b.json() + "{}\n", "\ufeff" + b.json(), b.json().stripTrailing(),
                b.json().replace("\"status\":", "\"status\":\"COMPLETE\",\"status\":"),
                b.json().replace("\"status\":", "\"other\":1,\"status\":"),
                b.json().replace("\"version\":null,", ""),
                b.json().replace("\"major\":1", "\"major\":1.0"),
                b.json().replace("\"major\":1", "\"major\":\"1\""))) {
            assertNotEquals(b.json(), json);
            rejects(i, text(b, json, b.html(), b.log()));
        }
    }

    @Test void validateStructureEvenWhenJsonEchoesForgedStructure() throws Exception {
        var b = bundle(false);
        var i = inventory(false);
        var r = b.report();
        rejects(i, model(b, new Report(i, Status.ISSUES, r.edges(), r.issues())));
        rejects(i, model(b, new Report(i, Status.COMPLETE, List.of(), List.of())));
        rejects(i, model(b, new Report(i, Status.COMPLETE, r.edges().reversed(), List.of())));
        var edges = new ArrayList<>(r.edges());
        edges.set(0, new Edge(edges.getFirst().manifest(), 0, Resolution.MATCH, List.of("unknown/manifest.json")));
        rejects(i, model(b, new Report(i, Status.COMPLETE, edges, List.of())));
        rejects(i, model(b, new Report(inventory(true), Status.COMPLETE, r.edges(), List.of())));
    }

    @Test void rejectNonmatchingHtmlAndCoherentOmissionOfRequiredEvidence() throws Exception {
        var b = bundle(false);
        var i = inventory(false);
        rejects(i, text(b, b.json(), b.html() + "<p>control</p>\n", b.log()));
        rejects(i, text(b, b.json(), b.html().replace("Azul &amp; Sur", "Azul & Sur"), b.log()));
        String line = b.log().lines().filter(s -> s.contains("@minecraft/server")).findFirst().orElseThrow();
        rejects(i, text(b, b.json(), b.html().replace(line + "\n", ""), b.log().replace(line + "\n", "")));
        rejects(i, text(b, b.json(), b.html(), b.log().replace("Azul & Sur", "Azul\rSur")));
    }
    @Test void utf8ByteCeilingAndScalarValidity() throws Exception {
        var b = bundle(true);
        var i = inventory(true);
        String tooLarge = "á".repeat(MAX_REPORT / 2) + "\n"; // UTF-16 length fits; UTF-8 does not.
        rejects(i, text(b, b.json(), b.html(), tooLarge));
        rejects(i, text(b, b.json(), b.html(), "Invalid scalar \ud800\n"));
    }
}
