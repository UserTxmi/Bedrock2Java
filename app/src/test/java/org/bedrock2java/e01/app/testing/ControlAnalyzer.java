package org.bedrock2java.e01.app.testing;

import static org.bedrock2java.e01.Ports.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.security.*;
import java.util.*;

/** Deliberately synthetic test-only SPI for A's independent installed-command exercises. */
public final class ControlAnalyzer implements Analyzer {
    static String sha(byte[] b) { try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
        catch (NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);} }
    private static String itemId(Snapshot input) {
        try {
            return new ObjectMapper().readTree(input.files().get("BP/items/lima.json").data())
                    .requiredAt("/minecraft:item/description/identifier").textValue();
        } catch (IOException invalidFixture) {
            throw new IllegalArgumentException("Invalid control input.", invalidFixture);
        }
    }
    @Override public Analysis analyze(Snapshot input, Mode mode) {
        if ("timeout".equals(System.getenv("E01_CONTROL_CASE"))) {
            try { Thread.sleep(60000); } catch (InterruptedException done) { Thread.currentThread().interrupt(); }
        }
        var icon = input.files().get("RP/textures/items/lima.png");
        if(icon==null) return new Rejected(List.of(new Finding("TEXTURE-001",Severity.ERROR,"b2j_test:missing",
            "RP/textures/items/missing.png","/minecraft:item/components/minecraft:icon",Fidelity.INVALID,
            "Falta el icono.","No hay textura.","Detener.","Restaurar PNG.")));
        var uuid=UUID.fromString("01eea15b-7e62-55b0-b0ba-3c867aaf677a");
        var plan=new Plan(1,uuid,"b2j_"+uuid.toString().replace("-",""),new Item(itemId(input),"Test Lima",12),
                new Origin("BP/items/lima.json","RP/textures/items/lima.png","icon_lima"),icon,sha(icon.data()));
        var findings=new ArrayList<Finding>();
        for (var trace : List.of(Map.entry("EXACT-ID", "/minecraft:item/description/identifier"),
                Map.entry("EXACT-NAME", "/minecraft:item/components/minecraft:display_name/value"),
                Map.entry("EXACT-STACK", "/minecraft:item/components/minecraft:max_stack_size"),
                Map.entry("EXACT-ICON", "/minecraft:item/components/minecraft:icon/textures/default")))
            findings.add(new Finding(trace.getKey(),Severity.INFO,plan.item().id(),plan.origin().itemSource(),trace.getValue(),
                Fidelity.EXACT,"Valor de prueba.","Conservado.","Convertir.","Ninguno."));
        if ("loss".equals(System.getenv("E01_CONTROL_CASE"))) {
            boolean strict=mode==Mode.STRICT;
            findings.add(new Finding("LOSS-001",strict?Severity.ERROR:Severity.WARNING,plan.item().id(),plan.origin().itemSource(),
                "/minecraft:item/components/minecraft:glint",strict?Fidelity.UNSUPPORTED:Fidelity.PARTIAL,
                "Brillo presente.","Sin brillo.","Omitir brillo.","Revisar."));
            if(strict) return new Rejected(findings);
        }
        return new Ready(plan,findings);
    }
}
