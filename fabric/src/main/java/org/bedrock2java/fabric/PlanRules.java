package org.bedrock2java.fabric;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports.Origin;
import org.bedrock2java.e01.Ports.Plan;

/** Pure checks at the e01/v1 receiving boundary. In particular, origin strings are never opened. */
final class PlanRules {
    private static final Pattern PART = Pattern.compile("[a-z][a-z0-9_]{0,47}");
    private static final Pattern DEVICES = Pattern.compile("con|prn|aux|nul|com[1-9]|lpt[1-9]");
    // The section sign followed by an ASCII code in Bedrock text, not Unicode category FORMAT. Leave literal § punctuation intact.
    private static final Pattern BEDROCK_FORMAT = Pattern.compile("§[0-9A-Za-z]");
    private static final Set<String> RESERVED = Set.of("minecraft", "fabric", "java");
    private static final UUID NIL = new UUID(0, 0);

    private PlanRules() {}

    static void validate(Plan plan) {
        require(plan != null && plan.schema() == 1 && plan.pack() != null && !NIL.equals(plan.pack()));
        require(("b2j_" + plan.pack().toString().replace("-", "")).equals(plan.modId()));
        var item = plan.item();
        require(item != null && item.id() != null && item.id().length() <= 97);
        String[] id = item.id().split(":", -1);
        require(id.length == 2 && part(id[0]) && !RESERVED.contains(id[0]) && part(id[1]));
        require(item.stack() >= 1 && item.stack() <= 64 && name(item.name()));
        require(origin(plan.origin()));
        require(plan.pngSha256() != null && plan.pngSha256().length() == 64 && plan.png() != null);
        byte[] png = plan.png().data();
        require(png.length <= 65_536 && plan.pngSha256().equals(sha256(png)));
        require(PngProfile.accepts(png));
    }

    private static boolean name(String value) {
        if (value == null || value.length() > 160 || value.isBlank() || BEDROCK_FORMAT.matcher(value).find()) return false;
        return value.codePointCount(0, value.length()) <= 80 && value.codePoints().noneMatch(cp ->
                Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT
                        || Character.getType(cp) == Character.SURROGATE);
    }

    private static boolean origin(Origin origin) {
        return origin != null && part(origin.textureKey())
                && source(origin.itemSource(), "BP/items/", ".json")
                && source(origin.iconSource(), "RP/textures/items/", ".png");
    }

    private static boolean source(String path, String prefix, String suffix) {
        if (path == null || path.length() <= prefix.length() + suffix.length()
                || path.length() > prefix.length() + 48 + suffix.length()
                || !path.startsWith(prefix) || !path.endsWith(suffix)) return false;
        String stem = path.substring(prefix.length(), path.length() - suffix.length());
        return part(stem) && !DEVICES.matcher(stem).matches();
    }

    static boolean representableOnWindows(String id) {
        String[] parts = id.split(":", 2); // already validated, must not silently rename either asset component
        return !DEVICES.matcher(parts[0]).matches() && !DEVICES.matcher(parts[1]).matches();
    }

    private static boolean part(String s) {
        return s != null && s.length() <= 48 && PART.matcher(s).matches();
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e); // SHA-256 is mandatory in the target JDK.
        }
    }

    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid e01/v1 plan");
    }
}
