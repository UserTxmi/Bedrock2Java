package org.bedrock2java.e01.bedrock;

import java.util.Set;
import java.util.regex.Pattern;

public final class ItemRules {
    private static final Pattern STEM = Pattern.compile("[a-z][a-z0-9_]{0,47}");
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
                && s.codePoints().noneMatch(c -> Character.isISOControl(c) || Character.getType(c)==Character.FORMAT);
    }
}
