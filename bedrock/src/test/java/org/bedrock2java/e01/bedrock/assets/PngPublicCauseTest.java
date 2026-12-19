package org.bedrock2java.e01.bedrock.assets;

import org.bedrock2java.e01.bedrock.InputProblem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PngPublicCauseTest {
    @Test void oversizedPngAtDecoderBoundary() {
        var p=assertThrows(InputProblem.class,()->PngProfile.check(new byte[65_537],"b2j_test:lima","RP/textures/items/lima.png"));
        assertEquals("LIMIT-001",p.code());
        assertEquals("El PNG supera el límite de 64 KiB por archivo.",p.getMessage());
    }
}
