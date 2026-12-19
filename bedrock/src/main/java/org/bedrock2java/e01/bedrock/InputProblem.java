package org.bedrock2java.e01.bedrock;

/** Classified source error. It contains relative input locations, never host paths or parser dumps. */
public final class InputProblem extends Exception {
    private final String code, item, source, pointer;
    private final InputCause reason;

    public InputProblem(String code, String item, String source, String pointer, InputCause cause) {
        super(cause.description());
        this.reason = cause;
        this.code = code;
        this.item = item;
        this.source = source;
        this.pointer = pointer;
    }

    public InputCause reason() { return reason; }
    public String code() { return code; }
    public String item() { return item; }
    public String source() { return source; }
    public String pointer() { return pointer; }
}
