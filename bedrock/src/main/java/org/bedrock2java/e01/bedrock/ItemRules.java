package org.bedrock2java.e01.bedrock;

import java.util.Set;
import java.util.regex.Pattern;

public final class ItemRules {
    private static final Pattern STEM = Pattern.compile("[a-z][a-z0-9_]{0,47}");
    // Conservative e01/v1 literal policy on decoded text. Uppercase is reserved by policy,
    // not a claim about game rendering. No case folding or Unicode-wide alphanumeric class.
    private static final Pattern RESERVED_DISPLAY_PAIR = Pattern.compile("§[0-9A-Za-z]");
    private static final Set<String> RESERVED = Set.of("minecraft","fabric","java");
    private ItemRules() {}
    public static boolean stem(String text) { return text != null && STEM.matcher(text).matches(); }
    public static boolean id(String s) {
        if (s == null || s.length() > 97) return false;
        int colon = s.indexOf(':');
        if (colon < 1) return false;
        String namespace = s.substring(0, colon);
        return stem(namespace) && !RESERVED.contains(namespace) && stem(s.substring(colon+1));
    }
    public static boolean display(String s) {
        return s != null && !s.isBlank() && s.codePointCount(0,s.length()) <= 80 && StrictJson.scalarString(s)
                && !RESERVED_DISPLAY_PAIR.matcher(s).find()
                && s.codePoints().noneMatch(c -> Character.isISOControl(c) || Character.getType(c)==Character.FORMAT);
    }
}
