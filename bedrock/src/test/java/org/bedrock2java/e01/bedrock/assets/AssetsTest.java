package org.bedrock2java.e01.bedrock.assets;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import org.bedrock2java.e01.bedrock.InputProblem;
import org.bedrock2java.e01.bedrock.SourceItem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AssetsTest {
    private static final String ATLAS = "RP/textures/item_texture.json";
    private static final String ICON = "RP/textures/items/afresh.png";
    private static final String JSON = """
            {"resource_pack_name":"test","texture_name":"atlas.items",
             "texture_data":{"renamed_icon":{"textures":"textures/items/afresh"}}}
            """;
    private static SourceItem source(String key) {
        return new SourceItem(new UUID(1,2), "BP/items/other.json", "stage:other", "New", 7, key, null);
    }

    private static Map<String, byte[]> files(String json) {
        return new HashMap<>(Map.of(ATLAS, json.getBytes(StandardCharsets.UTF_8), ICON, AssetInputs.goodSplit()));
    }

    private static InputProblem rejects(Map<String, byte[]> files, String key, String code) {
        var failure = assertThrows(InputProblem.class, () -> Assets.resolve(files, source(key)));
        assertEquals(code, failure.code());
        return failure;
    }

    @Test void resolvesOnlySourceSelectedKeyPathAndRetainsExactSnapshotBytes() throws Exception {
        var files = files(JSON);
        byte[] original = files.get(ICON).clone();
        var asset = Assets.resolve(files, source("renamed_icon"));
        assertEquals(ICON, asset.path());
        assertArrayEquals(original, asset.png().data());
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original)), asset.sha256());
        Arrays.fill(files.get(ICON), (byte) 0);
        Arrays.fill(asset.png().data(), (byte) 0);
        assertArrayEquals(original, asset.png().data());
    }

    @Test void missingReportsDerivedSourcePath() {
        var files = files(JSON);
        files.remove(ICON);
        assertEquals(ICON, rejects(files, "renamed_icon", "TEXTURE-001").source());
    }

    @Test void wrongKeyIsNotMatchedByFallback() {
        var e = rejects(files(JSON), "other_key", "ITEM-001");
        assertEquals(ATLAS, e.source());
        assertEquals("/texture_data/other_key", e.pointer());
    }

    @Test void extraAtlasPropertiesAreNotSilentlyDiscarded() {
        var e = rejects(files(JSON.replace("\"resource_pack_name\"", "\"a/b~\":0,\"resource_pack_name\"")),
                "renamed_icon", "UNSUPPORTED-001");
        assertEquals("/a~1b~0", e.pointer());
        rejects(files(JSON.replace("\"renamed_icon\"", "\"extra\":{},\"renamed_icon\"")),
                "renamed_icon", "UNSUPPORTED-001");
    }

    @Test void rejectsBlankPackNameWrongAtlasAndNonStringPath() {
        rejects(files(JSON.replace("\"test\"", "\"  \"")), "renamed_icon", "ITEM-001");
        rejects(files(JSON.replace("atlas.items", "atlas.other")), "renamed_icon", "UNSUPPORTED-001");
        rejects(files(JSON.replace("\"textures/items/afresh\"", "[]")), "renamed_icon", "ITEM-001");
    }

    @Test void rejectsDuplicateAtlasPropertyOrMissingField() {
        rejects(files(JSON.replace("\"test\"", "\"test\",\"resource_pack_name\":\"new\"")),
                "renamed_icon", "JSON-001");
        var e = rejects(files(JSON.replace("\"textures\":\"textures/items/afresh\"", "")),
                "renamed_icon", "ITEM-001");
        assertEquals("/texture_data/renamed_icon/textures", e.pointer());
    }

    @Test void rejectsAliasedOrNonCanonicalTextureReferences() {
        for (String path : new String[]{"textures/items/Afresh", "textures/items/afresh.png",
                "textures/other/afresh", "textures/items/afresh/sub"}) {
            rejects(files(JSON.replace("textures/items/afresh", path)), "renamed_icon", "ITEM-001");
        }
    }

    @Test void rejectsReservedStemEvenWhenNoSuchFileExists() {
        var e = rejects(files(JSON.replace("textures/items/afresh", "textures/items/com1")),
                "renamed_icon", "PATH-001");
        assertEquals("/texture_data/renamed_icon/textures", e.pointer());
    }

    @Test void neverIgnoresExtraUnselectedIcon() {
        var files = files(JSON);
        files.put("RP/textures/items/second.png", files.get(ICON));
        rejects(files, "renamed_icon", "UNSUPPORTED-001");
    }
}
