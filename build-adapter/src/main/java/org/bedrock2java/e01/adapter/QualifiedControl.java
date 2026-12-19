package org.bedrock2java.e01.adapter;

import java.util.Map;

/** Release-owned evidence: never discovered in a cache, modified by an operator, or compared to a product JAR. */
final class QualifiedControl {
    // Identifier of the currently implemented recipe; never use this constant to construct a historical entry.
    private static final String CURRENT_RECIPE = "e01-originals/v2";
    private record Release(String catalog, String layout, String recipe) {}
    record Attestation(String source, String revision, long controlBytes, String controlSha256) {}

    // Independently reviewed against e01/v1 and the unchanged R2 preparation, staging and capsule.
    // D132 attests one fixed control, not reproducibility, permissions on this host, or any product.
    private static final Map<Release, Attestation> CONTROLS = Map.of(
        new Release("94b20051f58813d27b046cc2dc566c53283a841c9c11777ee99fbbefdd1f6145",
                    "a8ce1c904e88ad48c083a9ddd731d2b41224886740424616e4666e812ce5a951",
                    "e01-originals/v2"),
        new Attestation("https://github.com/UserTxmi/Bedrock2Java/issues/15#issuecomment-7861588814",
                        "4d8430cf266d7ae2ffe70ebdffc8564939b1783b", 1619,
                        "837059a3971ff95ba9607b0dc2d541501792ac773b30b7ca2b8ef4574f3e0cf8"));

    private QualifiedControl() {}
    static void require(ArtifactCatalog pins, OriginalLayout.Original inputs) throws BuildStop {
        lookup(pins.fingerprint(), inputs.manifest(), CURRENT_RECIPE);
    }
    // Lookup only: callers cannot add attestations or choose the recipe used by the real Backend.
    static Attestation lookup(String catalog, String layout, String recipe) throws BuildStop {
        var match = CONTROLS.get(new Release(catalog, layout, recipe));
        if (match == null) throw BuildStop.unqualified();
        return match;
    }
}
