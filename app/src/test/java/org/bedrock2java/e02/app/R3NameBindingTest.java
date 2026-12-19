package org.bedrock2java.e02.app;

import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import static org.bedrock2java.e02.app.R3NameSamples.Change.*;
import static org.bedrock2java.e02.app.R3NameSamples.Vector.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.LINUX)
@ResourceLock(Resources.SYSTEM_ERR)
class R3NameBindingTest {
    @TempDir Path root;

    @ParameterizedTest(name = "full interchange {0}") @EnumSource(R3NameSamples.Vector.class)
    void intact(R3NameSamples.Vector v) throws Exception {
        var sample = R3NameSamples.make(v);
        R2RoleBindingTest.commandAt(root, sample.rendered(), sample.answer(INTACT), 0);
    }

    static Stream<Arguments> omissions() {
        return Stream.of(Arguments.of(N1, OMIT_MATCH_ROW), Arguments.of(N1, OMIT_NAMED_ROW),
                Arguments.of(N2, OMIT_NAMED_RESULT), Arguments.of(DISPLAY_REVERSED, OMIT_MATCH_ROW),
                Arguments.of(HEADER_ONLY, OMIT_NAMED_ROW), Arguments.of(RESOLUTION_HEADER_ONLY, OMIT_NAMED_RESULT),
                Arguments.of(NAME_AFTER_FIELDS, OMIT_MATCH_ROW), Arguments.of(INDEX_ONE_FIRST, OMIT_MATCH_ROW),
                Arguments.of(SOURCE_AND_DISPLAY_REVERSED, OMIT_NAMED_RESULT),
                Arguments.of(DISTINCT_REQUIREMENT, OMIT_NAMED_ROW),
                Arguments.of(HEADER_ONLY_DIFFERENT, OMIT_MATCH_ROW),
                Arguments.of(LITERAL_COMBINATION, OMIT_NAMED_RESULT));
    }

    @ParameterizedTest(name = "incomplete {0} {1}") @MethodSource("omissions")
    void incomplete(R3NameSamples.Vector v, R3NameSamples.Change change) throws Exception {
        var sample = R3NameSamples.make(v);
        var gold = sample.rendered().intact();
        var cut = sample.answer(change);
        assertSame(gold.report(), cut.report()); assertEquals(gold.json(), cut.json());
        assertNotEquals(gold.log(), cut.log()); assertNotEquals(gold.html(), cut.html());
        R2RoleBindingTest.commandAt(root, sample.rendered(), cut, 1);
    }
}
