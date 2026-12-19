package org.bedrock2java.e01.adapter;

import java.util.Map;

/** Installation-owned attestations, never computed from the cache or selected by a user option. */
final class QualifiedControl {
    private record Release(String catalog,String originals,String recipe) {}
    private static final String RECIPE="e01-originals/v2";
    // A new reviewed code revision must bind an actual isolated control JAR to catalog + layout + recipe.
    // No R2 control ran. A projection (even byte-perfect) or a successful module test is not an attestation.
    private static final Map<Release,String> CONTROL_JARS=Map.of();
    private QualifiedControl() {}
    static boolean hasEntryFor(ArtifactCatalog catalog) {
        return CONTROL_JARS.keySet().stream().anyMatch(k->k.catalog().equals(catalog.fingerprint()));
    }
    static void require(ArtifactCatalog pins,OriginalLayout.Original inputs) throws BuildStop {
        String result=CONTROL_JARS.get(new Release(pins.fingerprint(),inputs.manifest(),RECIPE));
        if(result==null || !result.matches("[0-9a-f]{64}")) throw BuildStop.unqualified();
    }
}
