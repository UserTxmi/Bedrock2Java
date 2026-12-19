package org.bedrock2java.e02.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ServiceLoader;
import java.util.stream.Stream;
import org.bedrock2java.inspect.Inspection.Reader;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

final class ReaderBoundaryTest {
    @TestFactory Stream<DynamicTest> receiptOrOneStableFault() {
        var services = ServiceLoader.load(Reader.class).stream().toList();
        assertEquals(1, services.size());
        Reader reader = services.getFirst().get();
        return ReaderBoundaryCases.cases().stream().map(c ->
                DynamicTest.dynamicTest(c.name(), () -> c.check().run(reader)));
    }
}
