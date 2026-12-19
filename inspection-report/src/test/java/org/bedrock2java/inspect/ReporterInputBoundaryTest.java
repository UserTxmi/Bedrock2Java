package org.bedrock2java.inspect;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Single-fault I-BC boundary pairs, using only synthetic DTOs and the installed Reporter. */
class ReporterInputBoundaryTest {
    private static final String ROOT = "manifest.json";
    private static final String ITEM = "items/fruit.json";
    private static final String POINTER = "/minecraft:item/description/identifier";

    private static Pack pack(String manifest, String name, List<Need> needs) {
        return new Pack(manifest, name, Samples.BP, Samples.ONE, Samples.BLUE.modules(), needs);
    }

    private static Entry manifest(Pack pack) throws Exception {
        // Keep source evidence coherent for each variant. No reader or source bytes reach the Reporter.
        ObjectNode json = (ObjectNode) Samples.JSON.readTree(Samples.BLUE_BYTES.data());
        ((ObjectNode) json.get("header")).put("name", pack.name());
        var needs = json.putArray("dependencies");
        for (Need need : pack.dependencies()) {
            needs.addObject().put("module_name", need.module()).put("version", need.requirement());
        }
        return Samples.file(pack.manifest(), new Payload(Samples.JSON.writeValueAsBytes(json)), Family.MANIFEST, List.of());
    }

    private static void singleLimit(Inventory ok, Inventory over) throws Exception {
        Reporter live = ProviderEvidenceTest.provider();
        Bundle before = live.render(ok);
        assertSame(ok, before.report().inventory());
        assertEquals(Status.COMPLETE, before.report().status());
        // A thrown Fault, rather than a returned partial or ISSUES Bundle, is the port contract.
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> live.render(over)).code());
        assertEquals(before, live.render(ok), "a rejection must not affect the next valid report");
    }

    private static Inventory looseFile(String component) throws Exception {
        Pack root = pack(ROOT, "Sintético", List.of());
        return new Inventory(SCHEMA, Layout.DIRECTORY, List.of(root),
            List.of(manifest(root), Samples.file(component, Samples.text("x"), Family.OTHER, List.of())));
    }

    @Test void singleOrdinaryAsciiComponentAt64Then65() throws Exception {
        // x sorts after manifest.json for both inputs; neither total path length nor depth is near its limit.
        String component = "x".repeat(64);
        singleLimit(looseFile(component), looseFile(component + "x"));
    }

    private static Inventory container(String stem) throws Exception {
        Pack root = pack(stem + ".mcpack!/manifest.json", "Sintético", List.of());
        return new Inventory(SCHEMA, Layout.MCADDON, List.of(root), List.of(manifest(root)));
    }

    @Test void virtualContainerLengthExcludesMarker() throws Exception {
        // One additional ASCII letter is the only change. Both references to the manifest stay coherent.
        String stem = "x".repeat(57);
        assertEquals(64, (stem + ".mcpack").length());
        singleLimit(container(stem), container(stem + "x"));
    }

    enum Field { HEADER_NAME, DEFINITION_ID, MODULE_NAME, REQUIREMENT }

    private static Inventory with(Field field, String value) throws Exception {
        Need named = new Need("", null, field == Field.MODULE_NAME ? value : "@demo/fruit",
            field == Field.REQUIREMENT ? value : "1.0.0-beta");
        Pack root = pack(ROOT, field == Field.HEADER_NAME ? value : "Sintético", List.of(named));
        String id = field == Field.DEFINITION_ID ? value : "demo:fruit";
        var data = Samples.JSON.createObjectNode();
        data.put("format_version", "1.20.60");
        data.putObject("minecraft:item").putObject("description").put("identifier", id);
        Entry item = Samples.file(ITEM, new Payload(Samples.JSON.writeValueAsBytes(data)),
            Family.ITEM, List.of(new Definition(id, POINTER)));
        return new Inventory(SCHEMA, Layout.DIRECTORY, List.of(root), List.of(item, manifest(root)));
    }

    @ParameterizedTest @EnumSource(Field.class)
    void projectedValueAt160Then161UnicodeScalars(Field field) throws Exception {
        String prefix = switch (field) {
            case DEFINITION_ID -> "demo:";
            case MODULE_NAME -> "@demo/";
            default -> "";
        };
        String value = prefix + "a".repeat(159 - prefix.length()) + "🍋";
        assertEquals(161, value.length()); // the final supplementary scalar uses two UTF-16 code units
        assertEquals(160, value.codePointCount(0, value.length()));
        singleLimit(with(field, value), with(field, value + "z"));
    }
}
