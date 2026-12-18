package b2j.smoke;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class SmokeMainTest {
    @Test
    void exercisesBothModulesAndRuntimeJsonDependency() throws IOException {
        assertEquals("Bedrock2Java smoke: sample", SmokeMain.describe("""
                {"schema": 1, "name": "sample"}
                """));
    }

    @Test
    void rejectsMalformedSyntheticJson() {
        assertThrows(IOException.class, () -> SmokeMain.describe("""
                {"schema": 1, "name": "sample",}
                """));
    }

    @Test
    void rejectsAnUnsupportedSchemaVersion() {
        assertThrows(IllegalArgumentException.class, () -> SmokeMain.describe("""
                {"schema": 2, "name": "sample"}
                """));
    }
}
