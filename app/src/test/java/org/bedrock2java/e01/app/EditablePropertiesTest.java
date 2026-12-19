package org.bedrock2java.e01.app;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Validate only inert configuration bytes, never execute an editable build. */
class EditablePropertiesTest {
    private static final String MOD = "b2j_0123456789abcdef0123456789abcdef";
    private static final List<String> LINES = List.of("archives_base_name=" + MOD,
            "org.gradle.daemon=false", "org.gradle.jvmargs=-Xmx1G", "org.gradle.java.installations.auto-download=false");

    @Test void orderAndJavaPropertyEscapesDoNotAffectIdentity() throws Exception {
        var config = "# order is not part of the contract\norg.gradle.java.installations.auto-download=false\n"
                + "org.gradle.jvmargs : -Xmx1G\norg.gradle.daem\\u006fn false\narchives_base_name=" + MOD;
        Receipts.checkEditableProperties(MOD, config.getBytes(StandardCharsets.ISO_8859_1));
    }

    @ParameterizedTest(name = "required entry {0}")
    @ValueSource(ints = {0,1,2,3})
    void anIncompleteDecodedSetIsRejected(int omitted) {
        var present = IntStream.range(0, LINES.size()).filter(i -> i != omitted).mapToObj(LINES::get).toList();
        var input = String.join("\n", present).getBytes(StandardCharsets.ISO_8859_1);
        assertEquals("JAR-001", assertThrows(Boundaries.Failure.class,
                () -> Receipts.checkEditableProperties(MOD, input)).code());
    }

    @Test void missingProjectPropertiesIsRejected() {
        assertEquals("JAR-001", assertThrows(Boundaries.Failure.class,
                () -> Receipts.checkEditableProperties(MOD, null)).code());
    }
}
