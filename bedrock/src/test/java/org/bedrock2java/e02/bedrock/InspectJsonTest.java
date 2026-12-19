package org.bedrock2java.e02.bedrock;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
import org.bedrock2java.inspect.Inspection;
import org.bedrock2java.inspect.Inspection.Fault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class InspectJsonTest {
    @Test
    void exposesOnlyTheRequestedShapeAndPreservesLiterals() throws Exception {
        var parsed = parse("""
                {"entries":[{"id":"Limón 🍋"},null,3.0,0,false],
                 "unknown":{"β":"\\uD83C\\uDF4B","literal":"\\\\u0041"}}
                """);
        var entries = parsed.field("entries");
        assertTrue(entries.isArray());
        assertEquals(5, entries.size());
        assertEquals("Limón 🍋", entries.element(0).field("id").text());
        assertNotNull(entries.element(1)); // Explicit JSON null is present.
        assertNull(entries.element(1).text());
        assertNull(InspectJson.integer(entries.element(2))); // No coercion.
        assertEquals(0, InspectJson.integer(entries.element(3)));
        assertNull(entries.element(4).text());
        assertNull(entries.element(-1));
        assertNull(entries.element(5));
        assertNull(parsed.field("absent"));
        assertEquals("🍋", parsed.field("unknown").field("β").text());
        assertEquals("\\u0041", parsed.field("unknown").field("literal").text());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", " ", "\uFEFF{}", "{} []", "null true", "/*comment*/{}", "[0,]", "{'field':1}",
            "{\"field\":01}", "{\"field\":NaN}", "{\"field\":Infinity}", "{\"field\":\"bad\nvalue\"}",
            "{\"x\":{\"id\":1,\"id\":2}}", "{\"ida\":1,\"id\\u0061\":2}", "\"\\uD83C\"",
            "\"\\uDF4B\"", "{\"\\uD800\":0}", "{\"field\":"
    })
    void rejectsStrictSyntaxWithoutEcho(String source) {
        Fault failure = assertThrows(Fault.class, () -> parse(source));
        assertEquals("JSON-001", failure.code());
        assertEquals("JSON-001", failure.getMessage());
        assertNull(failure.getCause());
    }

    @Test
    void rejectsNonUtf8WithoutAutodetection() {
        assertFault("JSON-001", new byte[]{(byte) 0xC3, (byte) 0x28});
        assertFault("JSON-001", new byte[]{'"', (byte) 0xED, (byte) 0xA0, (byte) 0x80, '"'});
        assertFault("JSON-001", "{}".getBytes(StandardCharsets.UTF_16LE));
    }

    @Test
    void fileBytesAndContainerDepthHaveInclusiveCeilings() throws Exception {
        String file = "{}" + " ".repeat(Inspection.MIB - 2);
        assertNotNull(parse(file));
        assertLimit(file + " ");
        assertNotNull(parse("[".repeat(48) + "0" + "]".repeat(48)));
        assertLimit("[".repeat(49) + "0" + "]".repeat(49));
    }

    @Test
    void tokenCeilingsIncludeContainersAndUnusedFieldsAndDoNotResetBetweenFiles() throws Exception {
        int fileTokens = 262_144;
        assertNotNull(parse(arrayOfZeros(fileTokens - 2))); // '[' and ']' each cost one.
        assertLimit(arrayOfZeros(fileTokens - 1)); // Just over the per-file ceiling.
        assertNotNull(parse("{\"unused\":" + arrayOfZeros(fileTokens - 5) + "}")); // Key also counts.
        assertLimit("{\"unused\":" + arrayOfZeros(fileTokens - 4) + "}");
        Budget aggregate = new Budget();
        byte[] same = bytes(arrayOfZeros(fileTokens - 2));
        for (int i = 0; i < 4; i++) assertNotNull(InspectJson.parse(same, aggregate));
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> InspectJson.parse(bytes("0"), aggregate)).code());
    }

    @Test
    void scalarLimitsApplyToKeysAndValuesNotUtf16Units() throws Exception {
        String max = "🍋".repeat(65_536);
        assertEquals(max, parse("\"" + max + "\"").text());
        assertEquals(0, InspectJson.integer(parse("{\"" + max + "\":0}").field(max)));
        assertLimit("\"" + max + "🍋\"");
        assertLimit("{\"" + max + "🍋\":0}");
        assertLimit("\"" + "a".repeat(65_537) + "\"");
        assertLimit("{\"" + "a".repeat(65_537) + "\":0}");
    }

    @Test
    void numberLengthCountsSignAndExponentWithoutEvaluatingMagnitude() throws Exception {
        assertNotNull(parse("9".repeat(64)));
        assertNotNull(parse("-" + "9".repeat(63)));
        assertNotNull(parse("1e" + "9".repeat(62)));
        assertNotNull(parse("9".repeat(62) + ".0"));
        assertLimit("9".repeat(65));
        assertLimit("-" + "9".repeat(64));
        assertLimit("1e" + "9".repeat(63));
        assertLimit("9".repeat(63) + ".0");
    }

    @Test
    void interruptionWinsOverDeadlineAndDeadlineIsCheckedDuringParsing() throws Exception {
        var time = new AtomicLong();
        Budget expired = new Budget(time::get);
        time.set(30_000_000_000L);
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> InspectJson.parse(bytes("0"), expired));
        } finally {
            Thread.interrupted();
        }
        assertEquals("LIMIT-001", assertThrows(Fault.class, () -> InspectJson.parse(bytes("0"), expired)).code());

        var clock = new AtomicLong();
        Budget ticking = new Budget(() -> clock.getAndAdd(1_000_000_000L));
        assertEquals("LIMIT-001", assertThrows(Fault.class,
                () -> InspectJson.parse(bytes(arrayOfZeros(32)), ticking)).code());
    }

    private static String arrayOfZeros(int size) { return "[" + "0,".repeat(size - 1) + "0]"; }

    private static byte[] bytes(String input) { return input.getBytes(StandardCharsets.UTF_8); }

    private static InspectJson.Value parse(String input) throws Fault, InterruptedException {
        return InspectJson.parse(bytes(input), new Budget());
    }

    private static void assertLimit(String source) { assertFault("LIMIT-001", bytes(source)); }

    private static void assertFault(String code, byte[] input) {
        assertEquals(code, assertThrows(Fault.class, () -> InspectJson.parse(input, new Budget())).code());
    }
}
