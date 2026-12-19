package org.bedrock2java.e01.analysis;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import org.bedrock2java.e01.Ports.Analysis;
import org.bedrock2java.e01.Ports.Ready;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/** Exact, independent public-copy oracles plus a baseline fingerprint of every other output field. */
final class SpanishFindingsTest {
    private static ObjectNode observe(String name, Analysis result) throws Exception {
        var json=FindingCases.JSON;
        ObjectNode machine=json.createObjectNode();
        machine.put("outcome",result instanceof Ready ? "Ready" : "Rejected");
        if(result instanceof Ready r) machine.set("plan",json.valueToTree(r.plan())); // includes the PNG bytes
        ArrayNode findings=machine.putArray("findings"), copy=json.createArrayNode();
        for(var f:result.findings()){
            findings.addArray().add(f.code()).add(f.severity().name()).add(f.item()).add(f.source())
                    .add(f.property()).add(f.fidelity().name());
            copy.addArray().add(f.cause()).add(f.impact()).add(f.action()).add(f.remedy());
        }
        var obs=json.createObjectNode(); obs.put("case",name);
        obs.put("machine",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(json.writeValueAsBytes(machine))));
        obs.set("copy",copy);
        return obs;
    }
    /** Diagnostic command: generate observations without reading expected values. Test JVM only. */
    public static void main(String[] args) throws Exception {
        for(var e:FindingCases.all().entrySet())
            System.out.println(FindingCases.JSON.writeValueAsString(observe(e.getKey(),e.getValue())));
    }
    @TestFactory Stream<DynamicTest> exactPublicFindings() throws Exception {
        JsonNode golden;
        try(var in=SpanishFindingsTest.class.getResourceAsStream("/org/bedrock2java/e01/analysis/es1-oracles.json")){
            assertNotNull(in,"Missing reviewed oracle"); golden=FindingCases.JSON.readTree(in);
        }
        var outcomes=FindingCases.all(); var cases=golden.required("cases"); var dictionary=golden.required("prose");
        assertEquals(outcomes.size(),cases.size(),"No silently removed or extra scenarios");
        List<DynamicTest> tests=new ArrayList<>();
        for(var e:outcomes.entrySet()) {
            var name=e.getKey(); var obs=observe(name,e.getValue()); var expected=cases.required(name);
            tests.add(dynamicTest(name,()->{
                assertEquals(expected.get(0).textValue(),obs.get("machine").textValue(),
                        "Outcome, ordered machine fields or full plan (including bytes) changed");
                var text=FindingCases.JSON.createArrayNode();
                for(var key:expected.get(1))text.add(dictionary.required(key.textValue()));
                assertEquals(text,obs.get("copy"),"Exact public cause, impact, action and remedy in order");
                assertFalse(obs.get("copy").toString().contains("private-input-marker"));
            }));
        }
        return tests.stream();
    }
}
