package org.bedrock2java.e02.app;

import java.util.BitSet;
import java.util.List;
import static org.bedrock2java.inspect.Inspection.*;

/** A typed Issue already owns its displayed field occurrences. They are not declaration
 * evidence, even when its detail embeds literal names, UUIDs or a resolution word.
 * The shortest cover of the five verbatim fields needs no fixed order or line wrapping.
 * Reserve just the field spans, not prose between them (which may contain a real edge).
 * Storage: five cursors/positions per search, a single bit per UTF-16 unit in the bounded log. */
final class DiagnosticSpans {
    private DiagnosticSpans() {}

    static BitSet reserve(List<Issue> issues, String log, DependencyWitnesses.Checkpoint time)
            throws Fault, InterruptedException {
        var reserved = new BitSet();
        for (var issue : issues) {
            time.check();
            claim(log, new String[]{issue.code(), issue.source(), issue.pointer(), issue.detail(), issue.remedy()},
                    reserved, time);
        }
        return reserved;
    }

    private static void claim(String text, String[] field, BitSet reserved, DependencyWitnesses.Checkpoint time)
            throws Fault, InterruptedException {
        int[] pos = new int[field.length];
        for (int i = 0; i < pos.length; i++) {
            pos[i] = find(text, field, i, 0, time);
            if (pos[i] < 0) return; // VisibleReceipt checks the required markers separately.
        }
        int[] best = new int[pos.length];
        int width = Integer.MAX_VALUE, steps = 0;
        while (true) {
            if ((steps++ & 127) == 0) time.check();
            int left = 0, end = 0;
            for (int i = 0; i < pos.length; i++) {
                if (pos[i] < pos[left]) left = i;
                end = Math.max(end, pos[i] + field[i].length());
            }
            if (end - pos[left] < width) {
                width = end - pos[left];
                System.arraycopy(pos, 0, best, 0, pos.length);
            }
            // No smaller cover can be found without moving a leftmost occurrence.
            pos[left] = find(text, field, left, pos[left] + 1, time);
            if (pos[left] < 0) break;
        }
        for (int i = 0; i < best.length; i++) reserved.set(best[i], best[i] + field[i].length());
    }

    private static int find(String text, String[] field, int i, int from, DependencyWitnesses.Checkpoint time)
            throws InterruptedException, Fault {
        for (int p = from; (p = text.indexOf(field[i], p)) >= 0; p++) {
            int end = p + field[i].length();
            // Do not assign the index 1 using the beginning of index 10, for example.
            if (i != 2 || end == text.length() || !Character.isDigit(text.charAt(end))) return p;
            time.check();
        }
        return -1;
    }
}
