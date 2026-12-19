package org.bedrock2java.e02.app;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.regex.Pattern;
import static org.bedrock2java.inspect.Inspection.*;

/** Validate transport shape and seal the file inventory against captured bytes, without re-parsing the add-on. */
final class InventoryReceipt {
    private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final String NIL = "00000000-0000-0000-0000-000000000000";

    private InventoryReceipt() {}
    static void require(boolean test) throws Fault {
        if (!test) throw new Fault("CONTRACT-001");
    }
    static void verify(View view, Inventory inv, InspectTime time) throws Fault, InterruptedException {
        time.check();
        require(inv != null && SCHEMA.equals(inv.schema()) && inv.layout() == view.layout());
        require(inv.files().size() == view.files().size() && inv.files().size() <= MAX_FILES);
        require(!inv.packs().isEmpty() && inv.packs().size() <= MAX_PACKS);
        var manifests = new HashSet<String>();
        String previous = "";
        int definitions = 0;
        long total = 0;
        var sha = sha256();
        for (Entry file : inv.files()) {
            time.check();
            require(file.path() != null && file.path().length() <= MAX_PATH && file.path().compareTo(previous) > 0);
            previous = file.path();
            var bytes = view.files().get(file.path());
            require(bytes != null && file.family() != null && file.bytes() == bytes.size()
                    && file.bytes() >= 0 && file.bytes() <= MAX_FILE);
            total += file.bytes();
            require(total <= MAX_TOTAL && file.sha256() != null && file.sha256().length() == 64);
            require(HexFormat.of().formatHex(sha.digest(bytes.data())).equals(file.sha256()));
            if (file.family() == Family.MANIFEST) manifests.add(file.path());
            require(file.definitions().size() <= 4096 - definitions);
            definitions += file.definitions().size();
            for (var definition : file.definitions()) {
                require(singleLine(definition.id(), 160) && singleLine(definition.pointer(), 240)
                        && definition.pointer().startsWith("/"));
            }
        }
        previous = "";
        for (var pack : inv.packs()) {
            time.check();
            require(pack.manifest() != null && pack.manifest().length() <= MAX_PATH && manifests.remove(pack.manifest())
                    && pack.manifest().compareTo(previous) > 0 && singleLine(pack.name(), 160));
            checkPack(pack);
            previous = pack.manifest();
        }
        require(manifests.isEmpty());
    }

    private static void checkPack(Pack p) throws Fault {
        require(uuid(p.uuid()) && version(p.version()) && !p.modules().isEmpty() && p.modules().size() <= 32
                && p.dependencies().size() <= 64);
        var ids = new HashSet<String>();
        ids.add(p.uuid());
        boolean behavior = false, resources = false;
        for (var m : p.modules()) {
            require(uuid(m.uuid()) && ids.add(m.uuid()) && version(m.version()));
            if ("resources".equals(m.type())) resources = true;
            else if ("data".equals(m.type()) || "script".equals(m.type())) behavior = true;
            else throw new Fault("CONTRACT-001");
        }
        require(!(behavior && resources));
        for (var d : p.dependencies()) {
            boolean byPack = uuid(d.uuid()) && version(d.version()) && "".equals(d.module()) && "".equals(d.requirement());
            boolean byName = "".equals(d.uuid()) && d.version() == null
                    && singleLine(d.module(), 160) && singleLine(d.requirement(), 160);
            require(byPack || byName);
        }
    }

    private static boolean uuid(String s) {
        return s != null && s.length() == 36 && !NIL.equals(s) && UUID.matcher(s).matches();
    }
    private static boolean version(Version v) {
        return v != null && part(v.major()) && part(v.minor()) && part(v.patch());
    }
    private static boolean part(int n) { return n >= 0 && n <= 65535; }

    static boolean singleLine(String s, int limit) {
        return s != null && !s.isEmpty() && s.length() <= 2 * limit
                && s.codePoints().anyMatch(c -> !Character.isWhitespace(c) && !Character.isSpaceChar(c))
                && s.codePointCount(0, s.length()) <= limit && s.codePoints().noneMatch(InventoryReceipt::unsafe);
    }

    static boolean unsafe(int c) {
        return Character.isISOControl(c) || c >= 0xd800 && c <= 0xdfff || c == 0x2028 || c == 0x2029
                || c == 0x061c || c == 0x200e || c == 0x200f || (c >= 0x202a && c <= 0x202e)
                || (c >= 0x2066 && c <= 0x2069);
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
