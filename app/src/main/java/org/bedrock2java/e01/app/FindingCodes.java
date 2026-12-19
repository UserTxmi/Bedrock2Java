package org.bedrock2java.e01.app;

import java.util.Map;
import java.util.Set;
import org.bedrock2java.e01.Ports.Fidelity;
import org.bedrock2java.e01.Ports.Finding;
import org.bedrock2java.e01.Ports.Severity;

/** The four named e01/v1 traces are typed findings, not general-purpose diagnostic codes. */
final class FindingCodes {
    private FindingCodes() {}
    // Frozen e01/v1 diagnostics, A's internal failures, and the legacy MAP-001 fixture.
    // Do not log arbitrary provider-chosen strings just because they resemble a numbered code.
    private static final Set<String> DIAGNOSTICS = Set.of(
            "ANALYSIS-001", "BUILD-001", "CACHE-001", "CANCELLED", "HOST-001", "IO-001",
            "ITEM-001", "JAR-001", "JSON-001", "LIMIT-001", "LOSS-001", "MAP-001",
            "OUTPUT-001", "PACK-001", "PATH-001", "PLAN-001", "PROVIDER-001", "REPORT-001",
            "TEXTURE-001", "TEXTURE-002", "UNSUPPORTED-001");
    private static final String COMPONENT = "/minecraft:item/components/minecraft:";
    private static final Map<String,Set<String>> EXACT = Map.of(
            "EXACT-ID", Set.of("/minecraft:item/description/identifier"),
            "EXACT-NAME", Set.of(COMPONENT + "display_name", COMPONENT + "display_name/value"),
            "EXACT-STACK", Set.of(COMPONENT + "max_stack_size"),
            "EXACT-ICON", Set.of(COMPONENT + "icon", COMPONENT + "icon/textures/default"));

    static String diagnostic(String code) {
        return code != null && code.length() <= 24 && DIAGNOSTICS.contains(code) ? code : "IO-001";
    }

    static boolean accepts(Finding f) {
        if (f == null || f.code() == null || f.code().length() > 24 ||
                f.severity() == null || f.fidelity() == null) return false;
        var pointers = EXACT.get(f.code());
        if (pointers == null) return f.code().equals(diagnostic(f.code()));
        return f.severity() == Severity.INFO && f.fidelity() == Fidelity.EXACT &&
                f.property() != null && f.property().length() <= 64 && pointers.contains(f.property());
    }

    static boolean namedExact(String code) { return EXACT.containsKey(code); }

    static boolean hasAllProperties(Set<String> traces) {
        return EXACT.values().stream().allMatch(pointers -> pointers.stream().anyMatch(traces::contains));
    }
}
