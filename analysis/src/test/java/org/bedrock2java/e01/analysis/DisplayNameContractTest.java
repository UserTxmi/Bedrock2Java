package org.bedrock2java.e01.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.stream.Stream;
import org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.analysis.planner.Planner;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.SourceItem;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class DisplayNameContractTest {
    private static final Analyzer PROVIDER = ServiceLoader.load(Analyzer.class).findFirst().orElseThrow();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String LIMA = "BP/items/lima.json";
    private static final String ID = "b2j_demo:lima";
    private static final String TYPED_ITEM = "citrus:zest";
    private static final String TYPED_SOURCE = "BP/items/extra.json";
    private static final String COMPONENTS = "/minecraft:item/components/";
    private static final String NAME = COMPONENTS + "minecraft:display_name/value";
    private static final String GLINT = COMPONENTS + "minecraft:glint";
    private static final Map<String, String> EXACT = Map.of(
            "EXACT-ID", "/minecraft:item/description/identifier",
            "EXACT-NAME", NAME,
            "EXACT-STACK", COMPONENTS + "minecraft:max_stack_size",
            "EXACT-ICON", COMPONENTS + "minecraft:icon/textures/default");

    // Wire tokens, not pre-decoded mapper trees. In particular the second form
    // really contains backslash, 'u' and four hex digits in the JSON source.
    private static Snapshot named(String token, boolean glint) throws Exception {
        var files = new HashMap<>(Vectors.input("lima").files());
        String source = new String(files.get(LIMA).data(), StandardCharsets.UTF_8);
        assertTrue(source.contains("\"Test Lima\""));
        String changed = source.replace("\"Test Lima\"", token);
        if (glint) {
            String anchor = "\"minecraft:display_name\":";
            assertTrue(changed.contains(anchor));
            changed = changed.replace(anchor, "\"minecraft:glint\":true," + anchor);
        }
        files.put(LIMA, new Bytes(changed.getBytes(StandardCharsets.UTF_8)));
        return new Snapshot(files);
    }

    private static Analysis direct(String name, boolean glint, Mode mode) throws Exception {
        return direct(name, glint, mode, TYPED_ITEM, TYPED_SOURCE);
    }

    private static Analysis direct(String name, boolean glint, Mode mode, String id, String itemSource) throws Exception {
        var p = Vectors.plan("lima");
        var item = new SourceItem(p.pack(), itemSource, id, name, p.item().stack(), p.origin().textureKey(), glint);
        return Planner.plan(item, new Asset(p.origin().iconSource(), p.png(), p.pngSha256()), mode);
    }

    private static void rejected(Analysis actual, String id, String source) {
        var findings = assertInstanceOf(Rejected.class, actual).findings();
        assertEquals(1, findings.size(), "No EXACT trace or permissive loss may replace or accompany rejection");
        var finding = findings.getFirst();
        assertAll(() -> assertEquals("ITEM-001", finding.code()),
                () -> assertEquals(Severity.ERROR, finding.severity()),
                () -> assertEquals(Fidelity.INVALID, finding.fidelity()),
                () -> assertEquals(id, finding.item()), () -> assertEquals(source, finding.source()),
                () -> assertEquals(NAME, finding.property()));
    }

    private static Ready readyName(Analysis actual, String name) {
        var ready = assertInstanceOf(Ready.class, actual);
        assertEquals(name, ready.plan().item().name(), "preserve the original scalar sequence without normalization");
        return ready;
    }

    // E01 literal policy, not a claim about the game's treatment of uppercase.
    static Stream<Arguments> asciiPairCases() {
        return "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".chars().boxed()
                .flatMap(c -> Stream.of(Mode.values()).flatMap(mode -> Stream.of(false, true)
                        .map(glint -> Arguments.of((char) c.intValue(), mode, glint))));
    }

    @ParameterizedTest(name = "BC-01 {0} / {1} / glint={2}") @MethodSource("asciiPairCases")
    void rejectsEveryAsciiPairAtBothBoundaries(char code, Mode mode, boolean glint) throws Exception {
        String name = "Ci§" + code + "trus";
        assertAll(() -> rejected(PROVIDER.analyze(named(JSON.writeValueAsString(name), glint), mode), ID, LIMA),
                () -> rejected(direct(name, glint, mode, ID, LIMA), ID, LIMA));
    }

    static Stream<Arguments> wireCases() {
        var tokens = List.of("\"§CLima\"", "\"\\u00A7CLima\"", "\"Li§Lma§R\"",
                "\"§cLima\"", "\"\\u00A7cLima\"", "\"Li§lma§r!\"", "\"Li§om§ka\"");
        return tokens.stream().flatMap(token -> Stream.of(Mode.values()).flatMap(mode ->
                Stream.of(false, true).map(glint -> Arguments.of(token, mode, glint))));
    }

    @ParameterizedTest(name = "{0} / {1} / glint={2}") @MethodSource("wireCases")
    void wireFormattingRejectsInsteadOfStrippingOrConvertingToLoss(String token, Mode mode, boolean glint)
            throws Exception {
        var decoded = JSON.readValue(token, String.class);
        assertAll(() -> rejected(PROVIDER.analyze(named(token, glint), mode), ID, LIMA),
                () -> rejected(direct(decoded, glint, mode, ID, LIMA), ID, LIMA));
    }

    @ParameterizedTest @EnumSource(Mode.class)
    void literalUnicodeAndLimitsAtBothBoundaries(Mode mode) throws Exception {
        for (String name : List.of("§ 2", "§Ω", "fin §", "Limón 🍋", "\\u00A7CLima",
                "  e\u0301 • 葉 🍋  ", "ley § 12; fin §", "§🍋", "\\u00A7cLima",
                "x".repeat(79) + "🍋")) {
            readyName(PROVIDER.analyze(named(JSON.writeValueAsString(name), false), mode), name);
            readyName(direct(name, false, mode, ID, LIMA), name);
        }
        for (String name : List.of("x".repeat(80) + "🍋", "li\u200Dma", "li\nma")) {
            rejected(PROVIDER.analyze(named(JSON.writeValueAsString(name), false), mode), ID, LIMA);
            rejected(direct(name, false, mode, ID, LIMA), ID, LIMA);
        }
    }

    private static void exact(List<Finding> findings, Plan plan) {
        assertEquals(EXACT.size(), findings.size());
        var expected = new HashMap<>(EXACT);
        for (var f : findings) {
            assertTrue(expected.containsKey(f.code()), "unknown or duplicate exact trace: " + f.code());
            assertEquals(expected.remove(f.code()), f.property());
            assertEquals(plan.item().id(), f.item());
            assertEquals(plan.origin().itemSource(), f.source());
            assertEquals(Severity.INFO, f.severity());
            assertEquals(Fidelity.EXACT, f.fidelity());
        }
        assertTrue(expected.isEmpty());
    }

    @ParameterizedTest @ValueSource(strings = {"ruby", "azure", "lima"})
    void freezesFourExactTraceIdentities(String vector) throws Exception {
        var expected = Vectors.plan(vector);
        for (var mode : Mode.values()) {
            var ready = assertInstanceOf(Ready.class, PROVIDER.analyze(Vectors.input(vector), mode));
            assertEquals(expected, ready.plan());
            exact(ready.findings(), expected);
        }
    }

    @ParameterizedTest @ValueSource(strings = {"typed", "snapshot"})
    void permissiveGlintAddsASeparateLossToFourExactTraces(String boundary) throws Exception {
        String name = "Lima 🍋";
        var actual = boundary.equals("typed") ? direct(name, true, Mode.PERMISSIVE)
                : PROVIDER.analyze(named(JSON.writeValueAsString(name), true), Mode.PERMISSIVE);
        var ready = readyName(actual, name);
        assertEquals(5, ready.findings().size());
        exact(ready.findings().stream().filter(f -> !f.code().equals("LOSS-001")).toList(), ready.plan());
        var losses = ready.findings().stream().filter(f -> f.code().equals("LOSS-001")).toList();
        assertEquals(1, losses.size());
        var loss = losses.getFirst();
        assertEquals(Severity.WARNING, loss.severity());
        assertEquals(Fidelity.PARTIAL, loss.fidelity());
        assertEquals(ready.plan().item().id(), loss.item());
        assertEquals(ready.plan().origin().itemSource(), loss.source());
        assertEquals(GLINT, loss.property());
    }

    @ParameterizedTest @EnumSource(Mode.class)
    void ab01MissingHasExactProvenance(Mode mode) throws Exception {
        var findings = assertInstanceOf(Rejected.class, PROVIDER.analyze(Vectors.input("missing"), mode)).findings();
        assertEquals(1, findings.size());
        var f = findings.getFirst();
        assertAll(() -> assertEquals("TEXTURE-001", f.code()), () -> assertEquals(Severity.ERROR, f.severity()),
                () -> assertEquals(Fidelity.INVALID, f.fidelity()), () -> assertEquals("b2j_test:missing", f.item()),
                () -> assertEquals("RP/textures/items/missing.png", f.source()),
                () -> assertEquals(COMPONENTS + "minecraft:icon/textures/default", f.property()));
    }

    @ParameterizedTest @ValueSource(strings = {"snapshot", "typed"})
    void ba01And02LimaFindingsAreExact(String boundary) throws Exception {
        var expected = Vectors.plan("lima");
        for (var mode : Mode.values()) {
            for (boolean glint : List.of(false, true)) {
                String name = expected.item().name();
                var actual = boundary.equals("typed") ? direct(name, glint, mode, ID, LIMA)
                        : PROVIDER.analyze(named(JSON.writeValueAsString(name), glint), mode);
                boolean rejects = glint && mode == Mode.STRICT;
                if (rejects) {
                    assertInstanceOf(Rejected.class, actual);
                    assertEquals(1, actual.findings().size(), "strict glint produces only the loss");
                } else {
                    var ready = readyName(actual, name);
                    assertEquals(expected, ready.plan());
                    exact(ready.findings().stream().filter(f -> !f.code().equals("LOSS-001")).toList(), expected);
                    assertEquals(glint ? 5 : 4, ready.findings().size());
                }
                if (glint) {
                    var losses = actual.findings().stream().filter(f -> f.code().equals("LOSS-001")).toList();
                    assertEquals(1, losses.size());
                    var f = losses.getFirst();
                    assertAll(() -> assertEquals(rejects ? Severity.ERROR : Severity.WARNING, f.severity()),
                            () -> assertEquals(rejects ? Fidelity.UNSUPPORTED : Fidelity.PARTIAL, f.fidelity()),
                            () -> assertEquals(ID, f.item()), () -> assertEquals(LIMA, f.source()),
                            () -> assertEquals(GLINT, f.property()));
                }
            }
        }
    }
}
