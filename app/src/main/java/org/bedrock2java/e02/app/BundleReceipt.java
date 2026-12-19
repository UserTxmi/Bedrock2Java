package org.bedrock2java.e02.app;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import static org.bedrock2java.e02.app.InventoryReceipt.require;
import static org.bedrock2java.inspect.Inspection.*;

/** Verify three views of a validated record; no filename or markup from a provider is trusted for publication. */
final class BundleReceipt {
    private static final String OPEN = "<!doctype html><html lang=\"es\"><meta charset=\"utf-8\">"
            + "<title>Inspección Bedrock</title><body><pre>";
    private static final String CLOSE = "</pre></body></html>\n";
    record Bytes(byte[] json, byte[] html, byte[] log) {}
    private BundleReceipt() {}

    static Bytes verify(Inventory inv, Bundle b, InspectTime time) throws Fault, InterruptedException {
        time.check();
        require(b != null && b.report() != null && inv.equals(b.report().inventory()));
        checkShape(inv, b.report(), time);
        byte[] json = encode(b.json(), time);
        byte[] html = encode(b.html(), time);
        byte[] log = encode(b.log(), time);
        ReceiptJson.verify(json, b.report(), time);
        escapedPage(b.html(), b.log(), time);
        new VisibleReceipt(b.log(), time).verify(b.report());
        time.check();
        return new Bytes(json, html, log);
    }

    private static void checkShape(Inventory inv, Report report, InspectTime time) throws Fault, InterruptedException {
        var packs = new HashMap<String, Pack>();
        int count = 0;
        for (var p : inv.packs()) {
            packs.put(p.manifest(), p);
            count += p.dependencies().size();
        }
        require(report.edges().size() == count && report.issues().size() <= count + inv.packs().size() + 1);
        require(report.status() == (report.issues().isEmpty() ? Status.COMPLETE : Status.ISSUES));
        int position = 0;
        for (var p : inv.packs()) for (int i = 0; i < p.dependencies().size(); i++) {
            time.check();
            var e = report.edges().get(position++);
            require(p.manifest().equals(e.manifest()) && e.index() == i && e.resolution() != null);
            require(e.candidates().size() <= packs.size());
            String previous = "";
            for (var path : e.candidates()) {
                require(path.length() <= MAX_PATH && packs.containsKey(path) && path.compareTo(previous) > 0);
                previous = path;
            }
        }
        for (Issue issue : report.issues()) {
            time.check();
            require(issue.source() != null && issue.source().length() <= MAX_PATH);
            Pack p = packs.get(issue.source());
            require(p != null && validLocation(p, issue) && InventoryReceipt.singleLine(issue.detail(), 512)
                    && InventoryReceipt.singleLine(issue.remedy(), 512));
        }
    }

    private static boolean validLocation(Pack p, Issue i) {
        if (i.code() == null || i.pointer() == null || i.pointer().length() > 32) return false;
        return switch (i.code()) {
            case "PACK-DUPLICATE", "PACK-SEPARATE" -> i.pointer().equals("/header/uuid");
            case "DEP-MISSING", "DEP-VERSION", "DEP-AMBIGUOUS" ->
                java.util.stream.IntStream.range(0, p.dependencies().size())
                        .anyMatch(n -> i.pointer().equals("/dependencies/" + n));
            default -> false;
        };
    }

    private static byte[] encode(String value, InspectTime time) throws Fault, InterruptedException {
        require(value != null && !value.isEmpty() && value.length() <= MAX_REPORT
                && value.charAt(0) != '\ufeff' && value.endsWith("\n"));
        int bytes = 0, checkAt = 0;
        for (int i = 0; i < value.length();) {
            if (i >= checkAt) { time.check(); checkAt = i + 4096; }
            int c = value.codePointAt(i);
            require(c == '\n' || !InventoryReceipt.unsafe(c));
            bytes += c <= 0x7f ? 1 : c <= 0x7ff ? 2 : c <= 0xffff ? 3 : 4;
            require(bytes <= MAX_REPORT);
            i += Character.charCount(c);
        }
        return value.getBytes(StandardCharsets.UTF_8);
    }

    /** Linear comparison with no allocation of an expanded HTML copy. */
    private static void escapedPage(String html, String log, InspectTime time) throws Fault, InterruptedException {
        require(html.startsWith(OPEN));
        int pos = OPEN.length();
        for (int i = 0; i < log.length(); i++) {
            if ((i & 4095) == 0) time.check();
            char c = log.charAt(i);
            String entity = switch (c) { case '&' -> "&amp;"; case '<' -> "&lt;"; case '>' -> "&gt;"; default -> null; };
            if (entity == null) {
                require(pos < html.length() && html.charAt(pos++) == c);
            } else {
                require(html.startsWith(entity, pos));
                pos += entity.length();
            }
        }
        require(pos + CLOSE.length() == html.length() && html.startsWith(CLOSE, pos));
    }
}
