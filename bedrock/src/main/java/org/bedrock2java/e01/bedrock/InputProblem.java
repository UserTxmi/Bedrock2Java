package org.bedrock2java.e01.bedrock;

/** Classified source error. It contains relative input locations, never host paths or parser dumps. */
public final class InputProblem extends Exception {
    private final String code, item, source, pointer;

    public InputProblem(String code, String item, String source, String pointer, String cause) {
        super(cause);
        this.code = code;
        this.item = item;
        this.source = source;
        this.pointer = pointer;
    }

    public String code() { return code; }
    public String item() { return item; }
    public String source() { return source; }
    public String pointer() { return pointer; }
}
