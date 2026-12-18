package org.bedrock2java.tech01.b.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bedrock2java.tech01.b.domain.ItemPipeline.Ir;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Origin;
import org.bedrock2java.tech01.b.domain.ItemPipeline.PackKey;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Problem;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Source;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Version;

/** No filesystem, golden outputs or JSON library. Run this class directly; no -ea flag required. */
public final class ItemPipelineTest {
    private static final PackKey BP = pack(1, 0);
    private static final PackKey RP = pack(2, 9);
    private static final String ITEM = "BP/items/other.json";
    private static final String KEY = "ore~rare/icon";
    private static final String PATH = "textures/items/geode";
    private static final String ID = "different:violet_ore";
    private static final String NAME = "Té \"violet\" \\ 萤";
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGMQX5n0HwAEHwIipZaA2gAAAABJRU5ErkJggg==");
    private static int checks;

    private ItemPipelineTest() {}

    private static PackKey pack(int key, int minor) {
        return new PackKey(new UUID(0L, key), new Version(1, minor, 0));
    }

    private static Source source(List<PackKey> deps, String id, String name, int stack, Map<String, String> atlas) {
        return new Source(BP, RP, deps, ITEM, id, name, stack, KEY, atlas);
    }

    private static Source normal() {
        return source(List.of(RP), ID, NAME, 37, Map.of(KEY, PATH));
    }

    private static void check(String criterion, boolean actual) {
        if (!actual) throw new AssertionError("FAIL: " + criterion);
        checks++;
        System.out.println("PASS " + criterion);
    }

    private interface Checked { void run() throws Exception; }

    private static void rejects(String label, String code, String file, String pointer, Checked op) throws Exception {
        try {
            op.run();
        } catch (Problem p) {
            check(label, p.code().equals(code) && p.source().equals(file) && p.pointer().equals(pointer));
            return;
        }
        throw new AssertionError("FAIL: accepted " + label);
    }

    private static void positive() throws Exception {
        var deps = new ArrayList<>(List.of(RP));
        var atlas = new HashMap<>(Map.of(KEY, PATH));
        Source src = source(deps, ID, NAME, 37, atlas);
        deps.clear();
        atlas.clear();
        Ir ir = ItemPipeline.interpret(src);
        check("immutable decoded source snapshot", src.dependencies().size() == 1 && src.atlas().size() == 1);
        check("typed IR values pass through", ir.id().equals(ID) && ir.name().equals(NAME) && ir.maxStackSize() == 37);
        check("key resolves to dynamic relative PNG", ir.sourcePng().equals("RP/" + PATH + ".png"));
        check("provenance points to selected dependency", ir.origins().get("dependency")
                .equals(new Origin("BP/manifest.json", "/dependencies/0")));
        check("provenance escapes JSON Pointer key", ir.origins().get("atlas").equals(
                new Origin("RP/textures/item_texture.json", "/texture_data/ore~0rare~1icon/textures")));
        check("name and bytes have separate origins", ir.origins().get("name").file().equals(ITEM)
                && ir.origins().get("sha256").file().equals(ir.sourcePng()));
        byte[] bytes = PNG.clone();
        var plan = ItemPipeline.plan(ir, Optional.of(bytes));
        bytes[0] = 0;
        plan.iconBytes()[1] = 0;
        check("planned bytes are independently owned", Arrays.equals(plan.iconBytes(), PNG));
        var item = plan.item();
        check("plan has interchange values", item.schema() == 1 && item.id().equals(ID) && item.name().equals(NAME)
                && item.maxStackSize() == 37 && item.icon().equals("icon.png"));
        check("hash is independently known", item.sha256().equals(
                "d2ccf3d881fb2da5e015a80066ea6520b72bbcbcbcef1b5a9bf8c9e6d536cba5"));
        var alternate = ItemPipeline.interpret(source(List.of(RP), "other:ore", "Other", 5, Map.of(KEY, PATH + ".png")));
        check("independent property edit changes IR",
                alternate.id().equals("other:ore") && alternate.maxStackSize() == 5 && alternate.name().equals("Other"));
        check("explicit PNG suffix not doubled", alternate.sourcePng().equals(ir.sourcePng()));
        rejects("missing texture maps to its actual relative source", "TEXTURE-001", ir.sourcePng(), "",
                () -> ItemPipeline.plan(ir, Optional.empty()));
    }

    private static void negatives() throws Exception {
        rejects("missing RP dependency", "MANIFEST-001", "BP/manifest.json", "/dependencies",
                () -> ItemPipeline.interpret(source(List.of(pack(6, 0)), ID, NAME, 1, Map.of(KEY, PATH))));
        rejects("same UUID not enough: require version", "MANIFEST-001", "BP/manifest.json", "/dependencies",
                () -> ItemPipeline.interpret(source(List.of(pack(2, 1)), ID, NAME, 1, Map.of(KEY, PATH))));
        rejects("ambiguous duplicate RP reference", "MANIFEST-001", "BP/manifest.json", "/dependencies",
                () -> ItemPipeline.interpret(source(List.of(RP, RP), ID, NAME, 1, Map.of(KEY, PATH))));
        String iconPtr = "/texture_data/ore~0rare~1icon/textures";
        rejects("missing atlas key", "ATLAS-001", "RP/textures/item_texture.json", iconPtr,
                () -> ItemPipeline.interpret(source(List.of(RP), ID, NAME, 1, Map.of())));
        for (String invalid : List.of("textures/../x", "/textures/p", "textures/./p", "textures//p", "textures\\p")) {
            rejects("unsafe atlas path: " + invalid, "PATH-001", "RP/textures/item_texture.json", iconPtr,
                    () -> ItemPipeline.interpret(source(List.of(RP), ID, NAME, 1, Map.of(KEY, invalid))));
        }
        for (int n : List.of(0, 65)) {
            rejects("stack outside range: " + n, "ITEM-003", ITEM, "/minecraft:item/components/minecraft:max_stack_size",
                    () -> ItemPipeline.interpret(source(List.of(RP), ID, NAME, n, Map.of(KEY, PATH))));
        }
        for (int n : List.of(1, 64)) {
            check("valid stack boundary: " + n,
                    ItemPipeline.interpret(source(List.of(RP), ID, NAME, n, Map.of(KEY, PATH))).maxStackSize() == n);
        }
        rejects("invalid identifier", "ITEM-001", ITEM, "/minecraft:item/description/identifier",
                () -> ItemPipeline.interpret(source(List.of(RP), "bad:../p", NAME, 1, Map.of(KEY, PATH))));
        rejects("control character in display name", "ITEM-002", ITEM, "/minecraft:item/components/minecraft:display_name/value",
                () -> ItemPipeline.interpret(source(List.of(RP), ID, "line\nbreak", 1, Map.of(KEY, PATH))));
    }

    public static void main(String[] args) throws Exception {
        positive();
        negatives();
        System.out.println("Total: " + checks + " passed");
    }
}
