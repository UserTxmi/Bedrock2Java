package org.bedrock2java.e02.app;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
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
        var manifests = new HashSet<String>();
        int declarations = 0;
        for (var p : inv.packs()) {
            manifests.add(p.manifest());
            declarations += p.dependencies().size();
        }
        var issues = report.issues();
        require(report.edges().size() == declarations && issues.size() <= declarations + manifests.size() + 1);
        require(report.status() == (issues.isEmpty() ? Status.COMPLETE : Status.ISSUES));
        int edgePosition = 0, issuePosition = 0;
        for (var p : inv.packs()) for (int i = 0; i < p.dependencies().size(); i++) {
            time.check();
            var edge = report.edges().get(edgePosition++);
            require(p.manifest().equals(edge.manifest()) && edge.index() == i && edge.resolution() != null);
            checkCandidates(edge, p.dependencies().get(i), manifests);
            String code = switch (edge.resolution()) {
                case MISSING -> "DEP-MISSING";
                case VERSION -> "DEP-VERSION";
                case AMBIGUOUS -> "DEP-AMBIGUOUS";
                case MATCH, EXTERNAL -> null;
            };
            if (code != null) {
                require(issuePosition < issues.size());
                var issue = issues.get(issuePosition++);
                require(code.equals(issue.code()) && p.manifest().equals(issue.source())
                        && ("/dependencies/" + i).equals(issue.pointer()));
                checkText(issue);
            }
        }
        checkPackageIssues(report, issuePosition, manifests, time);
    }

    /** Verify the reported shape, not UUID matches, version comparisons or reachability (owned by C). */
    private static void checkCandidates(Edge edge, Need need, Set<String> manifests) throws Fault {
        int n = edge.candidates().size();
        require(n <= manifests.size() && (need.version() == null) == (edge.resolution() == Resolution.EXTERNAL));
        require(switch (edge.resolution()) {
            case MATCH, VERSION -> n == 1;
            case AMBIGUOUS -> n >= 2;
            case MISSING, EXTERNAL -> n == 0;
        });
        String previous = "";
        for (String path : edge.candidates()) {
            require(path.length() <= MAX_PATH && manifests.contains(path) && path.compareTo(previous) > 0);
            previous = path;
        }
    }

    /** Remaining issues may describe duplicate headers in pack order, then one disconnected group. */
    private static void checkPackageIssues(Report report, int from, Set<String> manifests, InspectTime time)
            throws Fault, InterruptedException {
        String previous = "";
        for (int i = from; i < report.issues().size(); i++) {
            time.check();
            var issue = report.issues().get(i);
            require(issue.source() != null && issue.source().length() <= MAX_PATH
                    && manifests.contains(issue.source()) && "/header/uuid".equals(issue.pointer()));
            if ("PACK-DUPLICATE".equals(issue.code())) {
                require(issue.source().compareTo(previous) > 0);
                previous = issue.source();
            } else {
                require("PACK-SEPARATE".equals(issue.code()) && i + 1 == report.issues().size());
            }
            checkText(issue);
        }
    }

    private static void checkText(Issue issue) throws Fault {
        require(InventoryReceipt.singleLine(issue.detail(), 512) && InventoryReceipt.singleLine(issue.remedy(), 512));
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
