package org.bedrock2java.e01.analysis.planner;

import java.util.ArrayList;
import java.util.List;
import org.bedrock2java.e01.Ports;
import org.bedrock2java.e01.Ports.Fidelity;
import org.bedrock2java.e01.Ports.Finding;
import org.bedrock2java.e01.Ports.Severity;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.SourceItem;

/** Pure source → IR → compatibility → plan. No host or resource access. */
public final class Planner {
    static final String ID = "/minecraft:item/description/identifier";
    static final String COMPONENTS = "/minecraft:item/components";
    static final String NAME = COMPONENTS + "/minecraft:display_name/value";
    static final String STACK = COMPONENTS + "/minecraft:max_stack_size";
    static final String ICON = COMPONENTS + "/minecraft:icon/textures/default";
    static final String GLINT = COMPONENTS + "/minecraft:glint";

    private Planner() {}

    public static Ports.Analysis plan(SourceItem source, Asset asset, Ports.Mode mode) {
        var contractProblems = PlannerInput.check(source, asset, mode);
        if (!contractProblems.isEmpty()) {
            return new Ports.Rejected(contractProblems);
        }

        var ir = ItemIr.from(source, asset);
        var losses = compatibility(ir, mode);
        if (losses.stream().anyMatch(finding -> finding.severity() == Severity.ERROR)) {
            return new Ports.Rejected(losses);
        }

        var findings = new ArrayList<>(convertedProperties(ir));
        findings.addAll(losses);
        return new Ports.Ready(toPlan(ir), findings);
    }

    private static List<Finding> compatibility(ItemIr ir, Ports.Mode mode) {
        if (ir.glint() == ItemIr.Glint.NONE) {
            return List.of();
        }

        var strict = mode == Ports.Mode.STRICT;
        return List.of(new Finding(
                "LOSS-001", strict ? Severity.ERROR : Severity.WARNING,
                ir.identity().value(), ir.properties().source(), GLINT,
                strict ? Fidelity.UNSUPPORTED : Fidelity.PARTIAL,
                "El objeto de origen pide brillo y e01/v1 no puede conservarlo.",
                strict ? "El objeto no se puede convertir sin perder el brillo."
                        : "El objeto convertido no tendrá brillo.",
                strict ? "Se rechazó el objeto sin generar un plan."
                        : "Se omitió el brillo en el plan, tal como permite el modo permisivo.",
                "Si necesitás conservar el brillo, no uses la conversión parcial: e01/v1 no puede reproducirlo."
        ));
    }

    private static List<Finding> convertedProperties(ItemIr ir) {
        return List.of(
                preserved(ir, "EXACT-ID", ID, "Se conservó el identificador original."),
                preserved(ir, "EXACT-NAME", NAME, "Se conservó el nombre visible tal como está escrito."),
                preserved(ir, "EXACT-STACK", STACK, "Se conservó la cantidad máxima por pila."),
                preserved(ir, "EXACT-ICON", ICON, "Se conservaron sin cambios los bytes del PNG al que apunta el atlas.")
        );
    }

    private static Finding preserved(ItemIr ir, String code, String property, String action) {
        return new Finding(code, Severity.INFO, ir.identity().value(), ir.properties().source(),
                property, Fidelity.EXACT, "e01/v1 admite esta propiedad del objeto.",
                "El valor se mantiene sin cambios en el plan.", action, "No hace falta corregir nada.");
    }

    private static Ports.Plan toPlan(ItemIr ir) {
        var item = new Ports.Item(ir.identity().value(), ir.properties().name(), ir.properties().stack());
        var origin = new Ports.Origin(ir.properties().source(), ir.icon().source(), ir.icon().key());
        return new Ports.Plan(1, ir.pack(), "b2j_" + ir.pack().toString().replace("-", ""),
                item, origin, ir.icon().bytes(), ir.icon().sha256());
    }
}
