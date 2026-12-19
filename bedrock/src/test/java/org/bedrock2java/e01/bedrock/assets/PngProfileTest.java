package org.bedrock2java.e01.bedrock.assets;

import java.util.Arrays;
import org.bedrock2java.e01.bedrock.InputProblem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.bedrock2java.e01.bedrock.assets.AssetInputs.*;

final class PngProfileTest {
    private static final byte[] ROWS = scanlines(16, 16, 4);
    private static final byte[] COMPRESSED = zlib(ROWS);
    private static final byte[] VALID = image(COMPRESSED);

    private static void rejects(byte[] b, String code) {
        var e = assertThrows(InputProblem.class, () -> PngProfile.check(b, "foo:bar", "RP/textures/items/test.png"));
        assertEquals(code, e.code());
        assertEquals("foo:bar", e.item());
        assertEquals("RP/textures/items/test.png", e.source());
    }

    @Test void acceptsAllFilterKindsAndContiguousRepartitionedIdats() throws Exception {
        PngProfile.check(goodSplit(), "foo:bar", "RP/textures/items/test.png");
    }

    @Test void rejectsBadCrc() {
        byte[] corrupted = VALID.clone();
        corrupted[corrupted.length - 1] ^= 1;
        rejects(corrupted, "TEXTURE-002");
    }

    @Test void rejectsWrongSignatureAndTruncatedChunk() {
        byte[] b = VALID.clone();
        b[0] = 0;
        rejects(b, "TEXTURE-002");
        rejects(Arrays.copyOf(VALID, VALID.length - 1), "TEXTURE-002");
    }

    @Test void rejectsDataAfterIendAndStreamEnd() {
        rejects(concat(VALID, new byte[]{0}), "TEXTURE-002");
        rejects(image(concat(COMPRESSED, new byte[]{0})), "TEXTURE-002");
        rejects(image(concat(COMPRESSED, COMPRESSED)), "TEXTURE-002");
    }

    @Test void rejectsTooFewAndTooManyRowsAndInvalidFilter() {
        rejects(image(zlib(Arrays.copyOf(ROWS, ROWS.length - 1))), "TEXTURE-002");
        rejects(image(zlib(Arrays.copyOf(ROWS, ROWS.length + 1))), "TEXTURE-002");
        byte[] bad = ROWS.clone();
        bad[65 * 15] = 5;
        rejects(image(zlib(bad)), "TEXTURE-002");
    }

    @Test void rejectsCorruptZlibWithIndependentlyCorrectChunkCrc() {
        byte[] bad = COMPRESSED.clone();
        bad[bad.length - 1] ^= 1;
        rejects(image(bad), "TEXTURE-002");
        rejects(image(Arrays.copyOf(COMPRESSED, COMPRESSED.length - 2)), "TEXTURE-002");
    }

    @Test void rejectsMalformedOrdering() {
        rejects(concat(SIGNATURE, header(16, 16, 6), END), "TEXTURE-002");
        rejects(concat(SIGNATURE, END), "TEXTURE-002");
        rejects(concat(SIGNATURE, header(16, 16, 6), header(16, 16, 6), chunk("IDAT",COMPRESSED), END), "TEXTURE-002");
    }

    @Test void distinguishesUnsupportedProfileFromDamagedImage() {
        rejects(concat(SIGNATURE, header(1, 1, 6), chunk("IDAT", zlib(scanlines(1,1,4))), END), "UNSUPPORTED-001");
        rejects(concat(SIGNATURE, header(16, 16, 2), chunk("IDAT", zlib(scanlines(16,16,3))), END),
                "UNSUPPORTED-001");
        rejects(concat(SIGNATURE, header(16,16,6), chunk("tEXt",new byte[]{'n', 0, 'v'}),
                chunk("IDAT",COMPRESSED), END), "UNSUPPORTED-001");
        rejects(concat(SIGNATURE, header(16,16,1), END), "TEXTURE-002");
    }

    @Test void rejectsFileLargerThanCaptureBudgetBeforeParsing() {
        rejects(new byte[65_537], "LIMIT-001");
    }
}
