package org.bedrock2java.e01.analysis.planner;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports;
import org.bedrock2java.e01.Ports.Finding;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.ItemRules;
import org.bedrock2java.e01.bedrock.SourceItem;

/** Defense at the typed seam; syntactic PNG and source parsing stay in bedrock. */
final class PlannerInput {
    private static final String BP = "BP/manifest.json";
    private static final String ATLAS = "RP/textures/item_texture.json";
    private static final Pattern DOS_STEM = Pattern.compile("con|prn|aux|nul|com[1-9]|lpt[1-9]");
    private static final int MAX_PNG_BYTES = 64 * 1024;

    private PlannerInput() {}

    static List<Finding> check(SourceItem source, Asset asset, Ports.Mode mode) {
        var problems = new ArrayList<Finding>();
        var item = source != null && ItemRules.id(source.id()) ? source.id() : "";
        String itemPath = source != null && relativeFile(source.itemPath(), "BP/items/", ".json")
                ? source.itemPath() : "";
        if (mode == null) {
            problems.add(problem("MODE-001", item, itemPath, "", "A conversion mode is required.",
                    "Specify STRICT or PERMISSIVE."));
        }
        if (source == null) {
            problems.add(problem("ITEM-001", "", "", "", "No typed source item.", "Read the source item first."));
            return problems;
        }

        sourceProblems(source, problems, item, itemPath);
        assetProblems(asset, problems, item);
        return problems;
    }

    private static void sourceProblems(SourceItem source, List<Finding> problems, String item, String itemPath) {
        if (itemPath.isEmpty()) {
            problems.add(problem("PATH-001", item, "", "", "Invalid item source path.",
                    "Use a supported item JSON path inside BP/items."));
        }
        if (source.pack() == null || source.pack().getMostSignificantBits() == 0
                && source.pack().getLeastSignificantBits() == 0) {
            problems.add(problem("PACK-001", item, BP, "/header/uuid", "The BP header UUID is missing or nil.",
                    "Supply a non-nil BP header UUID."));
        }
        if (item.isEmpty()) {
            problems.add(problem("ITEM-001", "", itemPath, Planner.ID, "Unsupported or missing item identifier.",
                    "Use a valid, non-reserved namespace and lowercase item path."));
        }
        if (source.name() == null || source.name().length() > 160 || !ItemRules.display(source.name())) {
            problems.add(problem("ITEM-001", item, itemPath, Planner.NAME, "Invalid literal display name.",
                    "Use a nonblank name of at most 80 Unicode scalar values, without controls or format codes."));
        }
        if (source.stack() < 1 || source.stack() > 64) {
            problems.add(problem("ITEM-001", item, itemPath, Planner.STACK, "Stack limit is outside 1–64.",
                    "Use an integer stack limit from 1 through 64."));
        }
        if (!ItemRules.stem(source.iconKey())) {
            problems.add(problem("ITEM-001", item, itemPath, Planner.ICON, "Invalid item icon key.",
                    "Use a lowercase icon key in the item atlas."));
        }
    }

    private static void assetProblems(Asset asset, List<Finding> problems, String item) {
        if (asset == null || !relativeFile(asset.path(), "RP/textures/items/", ".png")) {
            problems.add(problem("TEXTURE-002", item, ATLAS, "/texture_data",
                    "No valid resolved icon was supplied by the atlas reader.",
                    "Resolve and validate the referenced icon first."));
            return;
        }
        if (asset.png() == null) {
            problems.add(problem("TEXTURE-002", item, asset.path(), "", "No icon bytes in the asset.",
                    "Supply the original validated PNG bytes."));
            return;
        }
        byte[] png = asset.png().data();
        if (png.length > MAX_PNG_BYTES) {
            problems.add(problem("LIMIT-001", item, asset.path(), "", "Icon exceeds the 64 KiB input budget.",
                    "Supply a validated PNG within the e01/v1 budget."));
        } else if (png.length == 0 || !digest(png).equals(asset.sha256())) {
            problems.add(problem("TEXTURE-002", item, asset.path(), "", "Empty icon or inconsistent icon digest.",
                    "Validate the icon and preserve its original bytes and lowercase SHA-256."));
        }
    }

    private static boolean relativeFile(String file, String prefix, String suffix) {
        if (file == null || file.length() < prefix.length() + suffix.length() + 1
                || file.length() > prefix.length() + suffix.length() + 48
                || !file.startsWith(prefix) || !file.endsWith(suffix)) {
            return false;
        }
        var stem = file.substring(prefix.length(), file.length() - suffix.length());
        return ItemRules.stem(stem) && !DOS_STEM.matcher(stem).matches();
    }

    private static String digest(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK lacks the mandatory SHA-256 algorithm", e);
        }
    }

    private static Finding problem(String code, String item, String source, String pointer,
                                   String cause, String remedy) {
        return new Finding(code, Ports.Severity.ERROR, item, source, pointer, Ports.Fidelity.INVALID,
                cause, "A faithful plan cannot be produced.", "Rejected the typed input.", remedy);
    }
}
