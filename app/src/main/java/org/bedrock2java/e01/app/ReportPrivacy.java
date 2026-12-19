package org.bedrock2java.e01.app;

import java.util.Set;
import java.util.regex.Pattern;

/** Validate by field and redact whole diagnostic values, never just a credential prefix. */
final class ReportPrivacy {
    private ReportPrivacy() {}
    static final String OMITTED = "[detalle omitido por privacidad]";
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z][a-z0-9_]{0,47}:[a-z][a-z0-9_]{0,47}");
    private static final Pattern SOURCE = Pattern.compile("(?:BP|RP)(?:/[A-Za-z0-9_-]{1,64}){0,4}/[A-Za-z0-9_-]{1,64}\\.(?:png|json)");
    private static final Pattern POINTER = Pattern.compile("/(?:[a-zA-Z0-9:_-]{1,80})(?:/[a-zA-Z0-9:_~-]{1,80}){0,12}");
    private static final Set<String> ROOTS = Set.of("minecraft:item", "format_version", "header",
            "modules", "dependencies", "texture_data", "texture_name", "resource_pack_name");
    private static final Pattern PRIVATE = Pattern.compile(
            "(?iu)(?:[a-z][a-z0-9+.-]*://|[a-z]:[/\\\\]|\\\\|(?<![\\p{L}\\p{N}_./-])/(?!\\s|$)|"
            + "(?:password|passwd|secret|credential|contraseña|token|api[ _-]?key|authorization|bearer|"
            + "cookie|private[ _-]?key|gh[pousr]_|github_pat_|xox[baprs]-|AKIA[0-9A-Z])|"
            + "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}|[A-Za-z0-9_+/=-]{32,})");
    // Distinguish explicit credential formats from ordinary item names such as token_bucket.
    private static final Pattern CREDENTIAL = Pattern.compile("(?i)(?:gh[pousr]_|github_pat_|xox[baprs]-|"
            + "glpat-|sk-(?:proj-|svcacct-)|sk_(?:live|test)_|(?:AKIA|ASIA)[A-Z0-9]{12,})");
    static boolean credential(String s) { return s != null && CREDENTIAL.matcher(s).find(); }
    private static final Pattern COMPONENT = Pattern.compile("[A-Za-z0-9_+@$.-]{1,140}");

    static String code(String s) { return FindingCodes.diagnostic(s); }
    static String findingCode(org.bedrock2java.e01.Ports.Finding f) {
        return FindingCodes.accepts(f) ? f.code() : "IO-001";
    }
    static String item(String s) { return empty(s) ? "" : matches(s, IDENTIFIER, 97) && !credential(s) ? s : OMITTED; }
    static String source(String s) { return empty(s) ? "" : matches(s, SOURCE, 400) && !credential(s) ? s : OMITTED; }

    static String pointer(String s) {
        if (empty(s)) return "";
        if (credential(s)) return OMITTED;
        if (matches(s, IDENTIFIER, 97) && s.startsWith("minecraft:")) return s;
        if (!matches(s, POINTER, 400)) return OMITTED;
        String first = s.substring(1).split("/", 2)[0];
        return ROOTS.contains(first) ? s : OMITTED;
    }

    static String prose(String s) {
        if (empty(s)) return "";
        if (s.length() > 1024 || credential(s) || PRIVATE.matcher(s).find() || s.codePoints().anyMatch(c ->
                Character.isISOControl(c) || Character.getType(c) == Character.FORMAT ||
                Character.getType(c) == Character.SURROGATE || c == 0xfffe || c == 0xffff ||
                c == 0x2028 || c == 0x2029)) return OMITTED;
        return s;
    }

    static boolean artifact(String s) {
        if (s == null || s.length() > 768 || credential(s) || !(s.startsWith("mod/") || s.startsWith("project/"))) return false;
        String[] parts = s.split("/", -1);
        if (parts.length > 24) return false;
        for (String p : parts) {
            if (!COMPONENT.matcher(p).matches() || p.equals(".") || p.equals("..") || p.startsWith(".")) return false;
        }
        return true;
    }

    private static boolean empty(String s) { return s == null || s.isEmpty(); }
    private static boolean matches(String s, Pattern p, int limit) {
        return s != null && s.length() <= limit && p.matcher(s).matches();
    }
}
