package org.bedrock2java.e01.app.testing;

import static org.bedrock2java.e01.Ports.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.*;
import java.util.*;

/** Scripted e01/v1 responses for the installed CLI. This SPI is never shipped or used for analysis. */
public final class ControlAnalyzer implements Analyzer {
    private static final String COMPONENT = "/minecraft:item/components/minecraft:";
    private static final String ID = "/minecraft:item/description/identifier";
    private static final String NAME = COMPONENT + "display_name/value";
    private static final String ICON = COMPONENT + "icon/textures/default";
    private static final String ITEM_SOURCE = "BP/items/lima.json";
    private static final String ICON_SOURCE = "RP/textures/items/lima.png";

    static String sha(byte[] b) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static String itemId(Snapshot input) {
        try {
            // R1 uses the same ordinary file names for its other:aux path control.
            return new ObjectMapper().readTree(input.files().get(ITEM_SOURCE).data()).requiredAt(ID).textValue();
        } catch (IOException invalidFixture) {
            throw new IllegalArgumentException("Invalid control input.", invalidFixture);
        }
    }

    private static Finding exact(Plan plan, String code, String pointer) {
        return new Finding(code, Severity.INFO, plan.item().id(), ITEM_SOURCE, pointer, Fidelity.EXACT,
                "Valor de prueba.", "Conservado.", "Convertir.", "No hace falta corregir nada.");
    }

    @Override public Analysis analyze(Snapshot input, Mode mode) {
        // Opt-in call counter in the private test harness only, even for a rejected analysis.
        String marker = System.getenv("E01_ANALYZER_MARKER");
        if (marker != null) {
            try {
                Files.writeString(Path.of(marker), "analysis\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException error) { throw new UncheckedIOException(error); }
        }
        String scenario = Objects.toString(System.getenv("E01_CONTROL_CASE"), "");
        if (scenario.equals("timeout")) {
            try { Thread.sleep(60000); } catch (InterruptedException done) { Thread.currentThread().interrupt(); }
        }
        var icon = input.files().get(ICON_SOURCE);
        if (icon == null) return new Rejected(List.of(new Finding("TEXTURE-001", Severity.ERROR,
                "b2j_test:missing", "RP/textures/items/missing.png", ICON, Fidelity.INVALID,
                "Falta el icono.", "No hay textura.", "Detener.", "Restaurá el PNG indicado por el atlas.")));
        String id = itemId(input);
        if (scenario.equals("formatted-name")) return new Rejected(List.of(new Finding("ITEM-001", Severity.ERROR,
                id, ITEM_SOURCE, NAME, Fidelity.INVALID, "Nombre con formato.", "Elemento inválido.",
                "Detener.", "Usar texto sin formato.")));
        var uuid = UUID.fromString("01eea15b-7e62-55b0-b0ba-3c867aaf677a");
        var plan = new Plan(1, uuid, "b2j_" + uuid.toString().replace("-", ""), new Item(id, "Test Lima", 12),
                new Origin(ITEM_SOURCE, ICON_SOURCE, "icon_lima"), icon, sha(icon.data()));
        boolean swap = scenario.equals("swapped-pointers");
        var findings = new ArrayList<>(List.of(exact(plan, "EXACT-ID", swap ? NAME : ID),
                exact(plan, "EXACT-NAME", swap ? ID : NAME),
                exact(plan, "EXACT-STACK", COMPONENT + "max_stack_size"), exact(plan, "EXACT-ICON", ICON)));
        if (scenario.equals("loss")) {
            boolean strict = mode == Mode.STRICT;
            var loss = new Finding("LOSS-001", strict ? Severity.ERROR : Severity.WARNING, id, ITEM_SOURCE,
                    COMPONENT + "glint", strict ? Fidelity.UNSUPPORTED : Fidelity.PARTIAL,
                    "Brillo presente.", strict ? "No se generará ningún objeto." : "El objeto convertido no tendrá brillo.",
                    strict ? "Detener." : "Omitir brillo.", "Revisar el componente de brillo.");
            if (strict) return new Rejected(List.of(loss));
            findings.add(loss);
        }
        return new Ready(plan, findings);
    }
}
