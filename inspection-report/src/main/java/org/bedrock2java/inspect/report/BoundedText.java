package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;

/** Enforces the encoded byte ceiling before each append without allocating an encoded copy. */
final class BoundedText {
    private final Budget budget;
    private final StringBuilder text = new StringBuilder();
    private int bytes;

    BoundedText(Budget budget) { this.budget = budget; }

    void append(String value) throws Fault, InterruptedException { append(value, 0, value.length()); }

    void append(String value, int start, int end) throws Fault, InterruptedException {
        budget.check();
        int next = bytes;
        int distance = 0;
        for (int i = start; i < end;) {
            int cp = value.codePointAt(i);
            int units = Character.charCount(cp);
            if ((cp >= Character.MIN_SURROGATE && cp <= Character.MAX_SURROGATE) || i + units > end)
                throw new Fault("CONTRACT-001");
            if (cp != '\n' && Character.isISOControl(cp)) throw new Fault("CONTRACT-001");
            next += cp <= 0x7f ? 1 : cp <= 0x7ff ? 2 : cp <= 0xffff ? 3 : 4;
            if (next > MAX_REPORT) throw new Fault("LIMIT-001");
            i += units;
            if (++distance == 4096) {
                budget.check();
                distance = 0;
            }
        }
        text.append(value, start, end);
        bytes = next;
    }

    @Override public String toString() { return text.toString(); }
}
