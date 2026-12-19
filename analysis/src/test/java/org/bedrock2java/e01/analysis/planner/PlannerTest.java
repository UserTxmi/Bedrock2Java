package org.bedrock2java.e01.analysis.planner;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.bedrock2java.e01.Ports;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.SourceItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.bedrock2java.e01.Ports.Fidelity;
import static org.bedrock2java.e01.Ports.Mode;
import static org.bedrock2java.e01.Ports.Severity;
import static org.junit.jupiter.api.Assertions.*;

class PlannerTest {
    private static final UUID PACK = UUID.fromString("5878d80e-e67e-4e4e-8cd7-307801baa7c0");
    private static final String ITEM_PATH = "BP/items/definition.json";
    private static final String ITEM_ID = "sample:leaf";
    private static final String NAME = "Folie \"día\" \uD83C\uDF3F";
    private static final String TEXTURE = "leaf_icon";

    @Test void plansUsingOnlyTheTypedSourceAndAsset() throws Exception {
        var asset = icon("leaf", 0xff166928);
        var ready = ready(source(13, null), asset, Mode.STRICT);

        assertEquals(1, ready.plan().schema());
        assertEquals(PACK, ready.plan().pack());
        assertEquals("b2j_5878d80ee67e4e4e8cd7307801baa7c0", ready.plan().modId());
        assertEquals(new Ports.Item(ITEM_ID, NAME, 13), ready.plan().item());
        assertEquals(new Ports.Origin(ITEM_PATH, "RP/textures/items/leaf.png", TEXTURE), ready.plan().origin());
        assertArrayEquals(asset.png().data(), ready.plan().png().data());
        assertEquals(asset.sha256(), ready.plan().pngSha256());

        var outsideCopy = ready.plan().png().data();
        outsideCopy[0] = 0;
        assertArrayEquals(asset.png().data(), ready.plan().png().data());
    }

    @Test void mapsEveryConvertedPropertyToItsSourceAndPointer() throws Exception {
        var ready = ready(source(13, null), icon("leaf", 0xff662200), Mode.STRICT);
        var expectedPointers = List.of(
                "/minecraft:item/description/identifier",
                "/minecraft:item/components/minecraft:display_name/value",
                "/minecraft:item/components/minecraft:max_stack_size",
                "/minecraft:item/components/minecraft:icon/textures/default"
        );
        assertEquals(expectedPointers, ready.findings().stream().map(Ports.Finding::property).toList());
        assertEquals(4, ready.findings().stream().map(Ports.Finding::code).distinct().count());
        for (var finding : ready.findings()) {
            assertEquals(ITEM_ID, finding.item());
            assertEquals(ITEM_PATH, finding.source());
            assertEquals(Severity.INFO, finding.severity());
            assertEquals(Fidelity.EXACT, finding.fidelity());
            assertFalse(finding.cause().isBlank());
            assertFalse(finding.impact().isBlank());
            assertFalse(finding.action().isBlank());
            assertFalse(finding.remedy().isBlank());
        }
    }

    @Test void editedSourceDrivesThePlanWithoutNormalization() throws Exception {
        var pack = UUID.fromString("7decae79-e4aa-4313-bbda-7f271e6f4be0");
        var name = "  e\u0301 \"sprout\" \uD83C\uDF31  ";
        var source = new SourceItem(pack, "BP/items/new_definition.json", "unseen:delta",
                name, 5, "different_icon", null);
        var asset = icon("sprout_1", 0xff2255ef);
        var plan = ready(source, asset, Mode.PERMISSIVE).plan();

        assertEquals(pack, plan.pack());
        assertEquals("b2j_7decae79e4aa4313bbda7f271e6f4be0", plan.modId());
        assertEquals(new Ports.Item("unseen:delta", name, 5), plan.item());
        assertEquals(new Ports.Origin("BP/items/new_definition.json",
                "RP/textures/items/sprout_1.png", "different_icon"), plan.origin());
        assertArrayEquals(asset.png().data(), plan.png().data());
        assertEquals(asset.sha256(), plan.pngSha256());
    }

    @Test void strictMakesAVisibleGlintLossARejection() throws Exception {
        var rejected = assertInstanceOf(Ports.Rejected.class,
                Planner.plan(source(12, true), icon("leaf", 0xff006600), Mode.STRICT));
        var loss = only(rejected.findings());
        assertEquals("LOSS-001", loss.code());
        assertEquals(Severity.ERROR, loss.severity());
        assertEquals(Fidelity.UNSUPPORTED, loss.fidelity());
        assertEquals(ITEM_ID, loss.item());
        assertEquals(ITEM_PATH, loss.source());
        assertEquals("/minecraft:item/components/minecraft:glint", loss.property());
        assertEquals("El objeto no se puede convertir sin perder el brillo.", loss.impact());
    }

    @Test void permissiveMakesTheOnlyApprovedLossExplicit() throws Exception {
        var asset = icon("leaf", 0xff006600);
        var absent = ready(source(12, null), asset, Mode.PERMISSIVE);
        var current = ready(source(12, true), asset, Mode.PERMISSIVE);
        assertEquals(absent.plan(), current.plan());
        assertEquals(absent.findings(), current.findings().subList(0, 4));
        var loss = only(current.findings().subList(4, current.findings().size()));
        assertEquals("LOSS-001", loss.code());
        assertEquals(Severity.WARNING, loss.severity());
        assertEquals(Fidelity.PARTIAL, loss.fidelity());
        assertEquals(ITEM_ID, loss.item());
        assertEquals(ITEM_PATH, loss.source());
        assertEquals("/minecraft:item/components/minecraft:glint", loss.property());
        assertEquals("El objeto convertido no tendrá brillo.", loss.impact());
    }

    @ParameterizedTest @EnumSource(Mode.class)
    void falseGlintIsEquivalentToAbsence(Mode mode) throws Exception {
        var asset = icon("leaf", 0xff006600);
        assertEquals(ready(source(12, null), asset, mode), ready(source(12, false), asset, mode));
    }

    @ParameterizedTest @ValueSource(ints = {1, 64})
    void acceptsTheExactStackBoundaries(int stack) throws Exception {
        assertEquals(stack, ready(source(stack, null), icon("leaf", 0xff000000), Mode.STRICT)
                .plan().item().stack());
    }

    @ParameterizedTest @ValueSource(ints = {0, 65})
    void rejectsTheAdjacentStackOverflowAndUnderflow(int stack) throws Exception {
        var finding = only(rejected(source(stack, null), icon("leaf", 0xff000000)).findings());
        assertEquals("ITEM-001", finding.code());
        assertEquals(Severity.ERROR, finding.severity());
        assertEquals(Fidelity.INVALID, finding.fidelity());
        assertEquals("/minecraft:item/components/minecraft:max_stack_size", finding.property());
    }

    @Test void acceptsMaximumIdPartsAndSupplementaryNameAtTheScalarLimit() throws Exception {
        var name = "x".repeat(79) + "\uD83C\uDF3F";
        var id = "n".repeat(48) + ":" + "p".repeat(48);
        var item = new SourceItem(PACK, ITEM_PATH, id, name, 1, TEXTURE, null);
        assertEquals(new Ports.Item(id, name, 1), ready(item, icon("leaf", 0xff000000), Mode.STRICT)
                .plan().item());
    }

    @ParameterizedTest @ValueSource(strings = {"minecraft:leaf", "fabric:leaf", "java:leaf", "Sample:leaf"})
    void rejectsUnsupportedIdentifiersWithoutRenaming(String id) throws Exception {
        var item = new SourceItem(PACK, ITEM_PATH, id, NAME, 1, TEXTURE, null);
        var finding = only(rejected(item, icon("leaf", 0xff000000)).findings());
        assertEquals("ITEM-001", finding.code());
        assertEquals("/minecraft:item/description/identifier", finding.property());
        assertEquals("", finding.item()); // The rejected identifier is not echoed into an item label.
    }

    @Test void rejectsInvalidNameValuesWithoutTrimming() throws Exception {
        var asset = icon("leaf", 0xff000000);
        var unsupported = List.of(" \t", "x".repeat(80) + "\uD83C\uDF3F", "tea\u200Dleaf",
                "mal\uD800formed", "new\nline");
        for (String name : unsupported) {
            var item = new SourceItem(PACK, ITEM_PATH, ITEM_ID, name, 4, TEXTURE, null);
            var finding = only(rejected(item, asset).findings());
            assertEquals("ITEM-001", finding.code());
            assertEquals("/minecraft:item/components/minecraft:display_name/value", finding.property());
        }
    }

    @Test void rejectsNilPackBeforeSynthesizingModId() throws Exception {
        var item = new SourceItem(new UUID(0, 0), ITEM_PATH, ITEM_ID, NAME, 4, TEXTURE, null);
        var finding = only(rejected(item, icon("leaf", 0xff000000)).findings());
        assertEquals("PACK-001", finding.code());
        assertEquals("BP/manifest.json", finding.source());
        assertEquals("/header/uuid", finding.property());
    }

    @Test void rejectsDigestMismatchWithoutAnAbsentTextureDiagnostic() throws Exception {
        var icon = icon("leaf", 0xff000000);
        var mismatch = new Asset(icon.path(), icon.png(), "0".repeat(64));
        var finding = only(rejected(source(12, null), mismatch).findings());
        assertEquals("TEXTURE-002", finding.code());
        assertEquals("RP/textures/items/leaf.png", finding.source());
    }

    @Test void refusesOversizedAssetAtTheTypedSeam() {
        var oversized = new Asset("RP/textures/items/leaf.png", new Ports.Bytes(new byte[65537]), "0".repeat(64));
        var finding = only(rejected(source(12, null), oversized).findings());
        assertEquals("LIMIT-001", finding.code());
    }

    private static SourceItem source(int stack, Boolean glint) {
        return new SourceItem(PACK, ITEM_PATH, ITEM_ID, NAME, stack, TEXTURE, glint);
    }

    private static Asset icon(String stem, int pixel) throws Exception {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(3, 7, pixel);
        var output = new ByteArrayOutputStream();
        try (var stream = new MemoryCacheImageOutputStream(output)) {
            assertTrue(ImageIO.write(image, "png", stream));
        }
        byte[] bytes = output.toByteArray();
        var digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        return new Asset("RP/textures/items/" + stem + ".png", new Ports.Bytes(bytes), digest);
    }

    private static Ports.Ready ready(SourceItem source, Asset asset, Mode mode) {
        return assertInstanceOf(Ports.Ready.class, Planner.plan(source, asset, mode));
    }

    private static Ports.Rejected rejected(SourceItem source, Asset asset) {
        return assertInstanceOf(Ports.Rejected.class, Planner.plan(source, asset, Mode.STRICT));
    }

    private static Ports.Finding only(List<Ports.Finding> findings) {
        assertEquals(1, findings.size());
        return findings.getFirst();
    }
}
