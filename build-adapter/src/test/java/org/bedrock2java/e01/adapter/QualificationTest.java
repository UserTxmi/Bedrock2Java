package org.bedrock2java.e01.adapter;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QualificationTest {
    private static final String CATALOG = "94b20051f58813d27b046cc2dc566c53283a841c9c11777ee99fbbefdd1f6145";
    private static final String LAYOUT = "a8ce1c904e88ad48c083a9ddd731d2b41224886740424616e4666e812ce5a951";
    private static final String RECIPE = "e01-originals/v2";
    @Test void exactReviewedTupleIsBoundToDirectionEvidence() throws Exception {
        var catalog = ArtifactCatalog.bundled();
        assertEquals(CATALOG, catalog.fingerprint());
        var record = QualifiedControl.lookup(CATALOG, LAYOUT, RECIPE);
        assertEquals(1619, record.controlBytes());
        assertEquals("837059a3971ff95ba9607b0dc2d541501792ac773b30b7ca2b8ef4574f3e0cf8", record.controlSha256());
        assertEquals("4d8430cf266d7ae2ffe70ebdffc8564939b1783b", record.revision());
        assertEquals("https://github.com/UserTxmi/Bedrock2Java/issues/15#issuecomment-7861588814", record.source());
        // Path fields are unused by the gate. Other checks verify that trusted materialization computes this manifest.
        QualifiedControl.require(catalog, new OriginalLayout.Original(null, null, LAYOUT, 268, 369630212));
    }
    @Test void changingOnlyCatalogFails() { rejects("0"+CATALOG.substring(1), LAYOUT, RECIPE); }
    @Test void changingOnlyLayoutFails() { rejects(CATALOG, "0"+LAYOUT.substring(1), RECIPE); }
    @Test void changingOnlyRecipeFails() { rejects(CATALOG, LAYOUT, "e01-originals/v3"); }
    private static void rejects(String catalog, String layout, String recipe) {
        assertEquals("CACHE-001", assertThrows(BuildStop.class,
                () -> QualifiedControl.lookup(catalog,layout,recipe)).code);
    }
}
